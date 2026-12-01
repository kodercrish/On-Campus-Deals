package com.oncampusdeals.gateway.security;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.stereotype.Component;

import com.oncampusdeals.gateway.config.GatewayProperties;

import reactor.core.publisher.Mono;

/**
 * Verifies the RS256 signature, expiry and issuer using the public key that auth-service
 * publishes. The key is downloaded on first use and cached, so there is no call per request.
 */
@Component
public class JwksTokenVerifier implements TokenVerifier {

    private final ReactiveJwtDecoder decoder;

    public JwksTokenVerifier(GatewayProperties props) {
        NimbusReactiveJwtDecoder nimbus = NimbusReactiveJwtDecoder
                .withJwkSetUri(props.jwksUrl().toString())
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();
        nimbus.setJwtValidator(JwtValidators.createDefaultWithIssuer(props.jwtIssuer()));
        this.decoder = nimbus;
    }

    @Override
    public Mono<VerifiedToken> verify(String token) {
        return decoder.decode(token)
                .map(jwt -> new VerifiedToken(jwt.getSubject(), jwt.getClaimAsString("role")))
                .filter(verified -> verified.userId() != null)
                .onErrorResume(BadJwtException.class, e -> Mono.empty())
                .onErrorMap(e -> !(e instanceof TokenUnavailableException), TokenUnavailableException::new);
    }
}
