package com.oncampusdeals.auth.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import com.oncampusdeals.auth.config.AuthProperties;
import com.oncampusdeals.auth.dto.LoginState;

/** Builds the two cookies: the session (our JWT) and the short-lived, signed login-state. */
@Component
public class CookieUtil {

    public static final String LOGIN_STATE_COOKIE = "login-state";

    private static final Logger log = LoggerFactory.getLogger(CookieUtil.class);
    private static final Duration STATE_TTL = Duration.ofMinutes(10);
    private static final String STATE_PATH = "/api/auth";

    private final AuthProperties props;
    private final Clock clock;
    private final byte[] stateKey;

    public CookieUtil(AuthProperties props, Clock clock) {
        this.props = props;
        this.clock = clock;
        String secret = props.cookie().stateSecret();
        if (secret == null || secret.isBlank()) {
            log.warn("LOGIN_STATE_SECRET is not set: using a random one. Fine for local dev; "
                    + "with several replicas a login could fail when the callback reaches another replica.");
            byte[] random = new byte[32];
            new SecureRandom().nextBytes(random);
            this.stateKey = random;
        } else {
            this.stateKey = secret.getBytes(StandardCharsets.UTF_8);
        }
    }

    public ResponseCookie sessionCookie(String jwt) {
        return base(props.cookie().name(), jwt, "/").maxAge(props.jwt().ttl()).build();
    }

    public ResponseCookie clearSessionCookie() {
        return base(props.cookie().name(), "", "/").maxAge(0).build();
    }

    public ResponseCookie loginStateCookie(LoginState loginState) {
        long expiresAt = clock.instant().plus(STATE_TTL).getEpochSecond();
        String payload = loginState.state() + "." + loginState.nonce() + "." + loginState.codeVerifier()
                + "." + expiresAt;
        String encoded = encode(payload.getBytes(StandardCharsets.UTF_8));
        return base(LOGIN_STATE_COOKIE, encoded + "." + sign(encoded), STATE_PATH).maxAge(STATE_TTL).build();
    }

    public ResponseCookie clearLoginStateCookie() {
        return base(LOGIN_STATE_COOKIE, "", STATE_PATH).maxAge(0).build();
    }

    /** Returns the saved state if the cookie is genuine and not expired, otherwise empty. */
    public Optional<LoginState> readLoginState(String cookieValue) {
        if (cookieValue == null) {
            return Optional.empty();
        }
        String[] parts = cookieValue.split("\\.");
        if (parts.length != 2) {
            return Optional.empty();
        }
        byte[] expected = sign(parts[0]).getBytes(StandardCharsets.US_ASCII);
        if (!MessageDigest.isEqual(expected, parts[1].getBytes(StandardCharsets.US_ASCII))) {
            return Optional.empty();
        }
        String[] fields = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8).split("\\.");
        if (fields.length != 4 || Long.parseLong(fields[3]) < clock.instant().getEpochSecond()) {
            return Optional.empty();
        }
        return Optional.of(new LoginState(fields[0], fields[1], fields[2]));
    }

    private ResponseCookie.ResponseCookieBuilder base(String name, String value, String path) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(props.cookie().secure())
                .sameSite("Lax")
                .path(path);
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(stateKey, "HmacSHA256"));
            return encode(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String encode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
