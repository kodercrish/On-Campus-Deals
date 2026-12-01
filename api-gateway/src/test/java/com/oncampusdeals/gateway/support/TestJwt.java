package com.oncampusdeals.gateway.support;

import java.time.Instant;
import java.util.Date;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

/** Plays the part of auth-service in tests: owns a key, publishes it as a JWKS and signs tokens. */
public class TestJwt {

    public static final String ISSUER = "oncampus-deals";
    private static final String KEY_ID = "test-key";

    private final RSAKey key = newKey();

    public static RSAKey newKey() {
        try {
            return new RSAKeyGenerator(2048).keyID(KEY_ID).generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The public key in JWKS format, as auth-service serves it. */
    public String jwks() {
        return new JWKSet(key.toPublicJWK()).toString();
    }

    public String token(String userId) {
        return token(userId, "student", Instant.now().plusSeconds(3600), ISSUER, key);
    }

    public String token(String userId, String role, Instant expires, String issuer, RSAKey signWith) {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(userId)
                .issuer(issuer)
                .issueTime(new Date())
                .expirationTime(Date.from(expires))
                .claim("role", role)
                .build();
        try {
            SignedJWT jwt = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signWith.getKeyID()).build(), claims);
            jwt.sign(new RSASSASigner(signWith));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    public RSAKey key() {
        return key;
    }
}
