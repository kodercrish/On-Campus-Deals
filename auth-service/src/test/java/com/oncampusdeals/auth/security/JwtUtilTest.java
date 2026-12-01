package com.oncampusdeals.auth.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;

import org.junit.jupiter.api.Test;

import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.SignedJWT;
import com.oncampusdeals.auth.TestData;
import com.oncampusdeals.auth.entity.User;

class JwtUtilTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC);
    private final User user = new User("Asha", "asha@campus.edu", clock.instant());

    @Test
    void tokenCarriesUserAndRoleAndVerifiesWithPublishedKey() throws Exception {
        JwtUtil jwtUtil = new JwtUtil(TestData.props(), clock);

        SignedJWT token = SignedJWT.parse(jwtUtil.issueToken(user));

        RSAKey publicKey = (RSAKey) JWKSet.parse(jwtUtil.publicJwks()).getKeyByKeyId(token.getHeader().getKeyID());
        assertThat(token.verify(new RSASSAVerifier(publicKey))).isTrue();
        assertThat(token.getJWTClaimsSet().getSubject()).isEqualTo(user.getUserId().toString());
        assertThat(token.getJWTClaimsSet().getStringClaim("role")).isEqualTo("student");
        assertThat(token.getJWTClaimsSet().getIssuer()).isEqualTo("oncampus-deals");
        assertThat(token.getJWTClaimsSet().getExpirationTime())
                .isEqualTo(Date.from(clock.instant().plusSeconds(24 * 3600)));
    }

    @Test
    void publishedKeyHasNoPrivatePart() {
        JwtUtil jwtUtil = new JwtUtil(TestData.props(), clock);

        String json = jwtUtil.publicJwks().toString();

        assertThat(json).contains("kty=RSA").doesNotContain("\"d\"").doesNotContain(" d=");
    }

    @Test
    void sameConfiguredKeyGivesSameKeyIdOnEveryReplica() throws Exception {
        String pem = newPrivateKeyPem();

        JwtUtil first = new JwtUtil(TestData.props("dev", pem, "s"), clock);
        JwtUtil second = new JwtUtil(TestData.props("dev", pem, "s"), clock);

        assertThat(SignedJWT.parse(first.issueToken(user)).getHeader().getKeyID())
                .isEqualTo(SignedJWT.parse(second.issueToken(user)).getHeader().getKeyID());
    }

    private static String newPrivateKeyPem() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        String body = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(pair.getPrivate().getEncoded());
        return "-----BEGIN PRIVATE KEY-----\n" + body + "\n-----END PRIVATE KEY-----";
    }
}
