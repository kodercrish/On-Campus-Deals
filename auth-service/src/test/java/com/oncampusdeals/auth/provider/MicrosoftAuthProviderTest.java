package com.oncampusdeals.auth.provider;

import static com.oncampusdeals.auth.TestData.CLIENT_ID;
import static com.oncampusdeals.auth.TestData.TENANT_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.oncampusdeals.auth.config.AuthProperties;
import com.oncampusdeals.auth.dto.LoginState;
import com.oncampusdeals.auth.dto.VerifiedIdentity;
import com.oncampusdeals.auth.exception.AuthException;

class MicrosoftAuthProviderTest {

    private static final String ISSUER = "https://login.microsoftonline.com/" + TENANT_ID + "/v2.0";
    private static final String TOKEN_URL = "https://login.microsoftonline.com/" + TENANT_ID + "/oauth2/v2.0/token";

    private final LoginState loginState = new LoginState("state-1", "nonce-1", "verifier-verifier-verifier-verifier-1234");

    private RSAKey msKey;
    private MockRestServiceServer server;
    private MicrosoftAuthProvider provider;

    @BeforeEach
    void setUp() throws Exception {
        msKey = new RSAKeyGenerator(2048).keyID("ms-key").generate();
        AuthProperties.Microsoft config = new AuthProperties.Microsoft(
                TENANT_ID, CLIENT_ID, "secret", "http://localhost:8080/api/auth/callback");
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        provider = new MicrosoftAuthProvider(config, builder.build(),
                MicrosoftAuthProvider.processor(config,
                        new ImmutableJWKSet<SecurityContext>(new JWKSet(msKey.toPublicJWK()))));
    }

    // ---- the URL we send the browser to ----

    @Test
    void authorizationUrlCarriesTheOpenIdAndPkceParameters() throws Exception {
        String url = provider.buildAuthorizationUrl(loginState, null);

        byte[] hash = MessageDigest.getInstance("SHA-256")
                .digest(loginState.codeVerifier().getBytes(StandardCharsets.US_ASCII));
        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(hash);

        assertThat(url).startsWith("https://login.microsoftonline.com/" + TENANT_ID + "/oauth2/v2.0/authorize?")
                .contains("client_id=" + CLIENT_ID)
                .contains("response_type=code")
                .contains("state=state-1")
                .contains("nonce=nonce-1")
                .contains("code_challenge=" + challenge)
                .contains("code_challenge_method=S256")
                .contains("redirect_uri=http%3A%2F%2Flocalhost%3A8080%2Fapi%2Fauth%2Fcallback")
                .contains("scope=openid%20profile%20email")
                .doesNotContain("login_hint");
        assertThat(url).doesNotContain(loginState.codeVerifier());   // the verifier itself never leaves our side
    }

    @Test
    void loginHintIsPassedOnWhenGiven() {
        assertThat(provider.buildAuthorizationUrl(loginState, "asha+x@campus.edu"))
                .contains("login_hint=asha%2Bx%40campus.edu");
    }

    // ---- checking the ID token ----

    @Test
    void validIdTokenGivesTheIdentity() throws Exception {
        VerifiedIdentity identity = provider.verifyIdToken(token(msKey, c -> { }), "nonce-1");

        assertThat(identity).isEqualTo(new VerifiedIdentity("microsoft", "oid-1", "asha@campus.edu", "Asha"));
    }

    @Test
    void fallsBackToPreferredUsernameWhenThereIsNoEmailClaim() throws Exception {
        String token = token(msKey, c -> c.claim("email", null).claim("preferred_username", "asha@upn.campus.edu"));

        assertThat(provider.verifyIdToken(token, "nonce-1").email()).isEqualTo("asha@upn.campus.edu");
    }

    @Test
    void wrongNonceIsRejected() throws Exception {
        assertRejected(token(msKey, c -> { }), "another-nonce");
    }

    @Test
    void tokenFromAnotherTenantIsRejected() throws Exception {
        assertRejected(token(msKey, c -> c.claim("tid", "99999999-0000-0000-0000-000000000000")), "nonce-1");
    }

    @Test
    void tokenForAnotherApplicationIsRejected() throws Exception {
        assertRejected(token(msKey, c -> c.audience("some-other-client")), "nonce-1");
    }

    @Test
    void wrongIssuerIsRejected() throws Exception {
        assertRejected(token(msKey, c -> c.issuer("https://evil.example/v2.0")), "nonce-1");
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        assertRejected(token(msKey, c -> c.expirationTime(Date.from(Instant.now().minusSeconds(3600)))), "nonce-1");
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() throws Exception {
        RSAKey attacker = new RSAKeyGenerator(2048).keyID("ms-key").generate();   // same key id, different key

        assertRejected(token(attacker, c -> { }), "nonce-1");
    }

    @Test
    void tokenWithoutAnyEmailIsRejected() throws Exception {
        String token = token(msKey, c -> c.claim("email", null));

        assertThatThrownBy(() -> provider.verifyIdToken(token, "nonce-1"))
                .isInstanceOf(AuthException.class)
                .extracting(e -> ((AuthException) e).getCode()).isEqualTo("NO_EMAIL");
    }

    // ---- the code exchange ----

    @Test
    void callbackTradesTheCodeForAnIdTokenAndReadsTheIdentity() throws Exception {
        server.expect(requestTo(TOKEN_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(containsString("code=the-code")))
                .andExpect(content().string(containsString("code_verifier=" + loginState.codeVerifier())))
                .andExpect(content().string(containsString("client_secret=secret")))
                .andRespond(withSuccess("{\"id_token\":\"" + token(msKey, c -> { }) + "\"}", MediaType.APPLICATION_JSON));

        VerifiedIdentity identity = provider.handleCallback("the-code", loginState);

        assertThat(identity.externalId()).isEqualTo("oid-1");
        server.verify();
    }

    @Test
    void failedCodeExchangeIsReportedAsATokenError() {
        server.expect(requestTo(TOKEN_URL)).andRespond(withBadRequest());

        assertThatThrownBy(() -> provider.handleCallback("bad-code", loginState))
                .isInstanceOf(AuthException.class)
                .extracting(e -> ((AuthException) e).getCode()).isEqualTo("TOKEN_EXCHANGE_FAILED");
    }

    @Test
    void refusesToStartWithoutMicrosoftSettings() {
        AuthProperties.Microsoft missing = new AuthProperties.Microsoft("", "", "", "");

        assertThatThrownBy(() -> new MicrosoftAuthProvider(missing, RestClient.create(), null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MS_TENANT_ID");
    }

    // ---- helpers ----

    private void assertRejected(String token, String nonce) {
        assertThatThrownBy(() -> provider.verifyIdToken(token, nonce))
                .isInstanceOf(AuthException.class)
                .extracting(e -> ((AuthException) e).getCode()).isEqualTo("INVALID_ID_TOKEN");
    }

    /** A well-formed Microsoft ID token, signed with the given key. The test can change any claim. */
    private static String token(RSAKey signingKey, Consumer<JWTClaimsSet.Builder> change) throws Exception {
        Instant now = Instant.now();
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .audience(CLIENT_ID)
                .subject("sub-1")
                .claim("oid", "oid-1")
                .claim("tid", TENANT_ID)
                .claim("nonce", "nonce-1")
                .claim("email", "asha@campus.edu")
                .claim("name", "Asha")
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(3600)));
        change.accept(claims);
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signingKey.getKeyID()).build(), claims.build());
        jwt.sign(new RSASSASigner(signingKey));
        return jwt.serialize();
    }
}
