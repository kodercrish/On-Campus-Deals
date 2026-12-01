package com.oncampusdeals.auth.provider;

import java.net.MalformedURLException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.ParseException;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.proc.BadJOSEException;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.proc.ConfigurableJWTProcessor;
import com.nimbusds.jwt.proc.DefaultJWTClaimsVerifier;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import com.oncampusdeals.auth.config.AuthProperties;
import com.oncampusdeals.auth.dto.LoginState;
import com.oncampusdeals.auth.dto.VerifiedIdentity;
import com.oncampusdeals.auth.exception.AuthException;

/**
 * Sign in with the institute's Microsoft account (OpenID Connect, authorization code flow with PKCE).
 * Everything Microsoft-specific lives in this class.
 */
@Component
@ConditionalOnProperty(name = "auth.provider", havingValue = "microsoft", matchIfMissing = true)
public class MicrosoftAuthProvider implements AuthProvider {

    public static final String NAME = "microsoft";

    private static final String LOGIN_HOST = "https://login.microsoftonline.com/";
    private static final String SCOPE = "openid profile email";

    private final AuthProperties.Microsoft config;
    private final RestClient http;
    private final ConfigurableJWTProcessor<SecurityContext> idTokenProcessor;

    @Autowired
    public MicrosoftAuthProvider(AuthProperties props, RestClient.Builder restClientBuilder) {
        this(props.microsoft(), restClientBuilder.build(), remoteProcessor(props.microsoft()));
    }

    // Tests pass their own HTTP client and key source.
    MicrosoftAuthProvider(AuthProperties.Microsoft config, RestClient http,
            ConfigurableJWTProcessor<SecurityContext> idTokenProcessor) {
        if (isBlank(config.tenantId()) || isBlank(config.clientId()) || isBlank(config.clientSecret())) {
            throw new IllegalStateException(
                    "Microsoft sign-in needs MS_TENANT_ID, MS_CLIENT_ID and MS_CLIENT_SECRET (or set AUTH_PROVIDER=dev locally)");
        }
        this.config = config;
        this.http = http;
        this.idTokenProcessor = idTokenProcessor;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String buttonLabel() {
        return "Sign in with Microsoft";
    }

    @Override
    public String buildAuthorizationUrl(LoginState loginState, String loginHint) {
        // Values go in as template variables so they are fully escaped (a "+" in an email must stay a "+").
        Map<String, String> values = new HashMap<>();
        values.put("client_id", config.clientId());
        values.put("redirect_uri", config.redirectUri());
        values.put("scope", SCOPE);
        values.put("state", loginState.state());
        values.put("nonce", loginState.nonce());
        values.put("code_challenge", codeChallenge(loginState.codeVerifier()));

        UriComponentsBuilder url = UriComponentsBuilder
                .fromUriString(LOGIN_HOST + config.tenantId() + "/oauth2/v2.0/authorize")
                .queryParam("response_type", "code")
                .queryParam("response_mode", "query")
                .queryParam("code_challenge_method", "S256");
        values.keySet().forEach(name -> url.queryParam(name, "{" + name + "}"));
        if (!isBlank(loginHint)) {
            values.put("login_hint", loginHint);
            url.queryParam("login_hint", "{login_hint}");
        }
        return url.encode().buildAndExpand(values).toUriString();
    }

    @Override
    public VerifiedIdentity handleCallback(String code, LoginState loginState) {
        return verifyIdToken(exchangeCode(code, loginState.codeVerifier()), loginState.nonce());
    }

    /** Trades the one-time code for tokens and returns the ID token. */
    private String exchangeCode(String code, String codeVerifier) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", config.clientId());
        form.add("client_secret", config.clientSecret());
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", config.redirectUri());
        form.add("code_verifier", codeVerifier);
        form.add("scope", SCOPE);

        try {
            Map<?, ?> response = http.post()
                    .uri(LOGIN_HOST + config.tenantId() + "/oauth2/v2.0/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(Map.class);
            Object idToken = response == null ? null : response.get("id_token");
            if (idToken == null) {
                throw new AuthException("TOKEN_EXCHANGE_FAILED");
            }
            return idToken.toString();
        } catch (RestClientException e) {
            throw new AuthException("TOKEN_EXCHANGE_FAILED", e);
        }
    }

    /** Checks signature, issuer, audience, expiry, tenant and nonce, then reads who the user is. */
    VerifiedIdentity verifyIdToken(String idToken, String expectedNonce) {
        try {
            JWTClaimsSet claims = idTokenProcessor.process(idToken, null);
            if (!expectedNonce.equals(claims.getStringClaim("nonce"))) {
                throw new AuthException("INVALID_ID_TOKEN");
            }
            String email = claims.getStringClaim("email");
            if (isBlank(email)) {
                email = claims.getStringClaim("preferred_username");
            }
            if (isBlank(email)) {
                throw new AuthException("NO_EMAIL");
            }
            String name = claims.getStringClaim("name");
            return new VerifiedIdentity(NAME, claims.getStringClaim("oid"), email, isBlank(name) ? email : name);
        } catch (ParseException | BadJOSEException | JOSEException e) {
            throw new AuthException("INVALID_ID_TOKEN", e);
        }
    }

    // ---- helpers ----

    private static ConfigurableJWTProcessor<SecurityContext> remoteProcessor(AuthProperties.Microsoft config) {
        try {
            URI keysUri = URI.create(LOGIN_HOST + config.tenantId() + "/discovery/v2.0/keys");
            return processor(config, JWKSourceBuilder.create(keysUri.toURL()).build());
        } catch (MalformedURLException e) {
            throw new IllegalStateException("Bad Microsoft tenant id: " + config.tenantId(), e);
        }
    }

    static ConfigurableJWTProcessor<SecurityContext> processor(AuthProperties.Microsoft config,
            JWKSource<SecurityContext> keys) {
        DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, keys));
        JWTClaimsSet mustMatch = new JWTClaimsSet.Builder()
                .issuer(LOGIN_HOST + config.tenantId() + "/v2.0")
                .claim("tid", config.tenantId())     // only accounts from our institute tenant
                .build();
        processor.setJWTClaimsSetVerifier(new DefaultJWTClaimsVerifier<>(
                config.clientId(), mustMatch, Set.of("sub", "exp", "iat", "oid", "nonce")));
        return processor;
    }

    private static String codeChallenge(String codeVerifier) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(codeVerifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
