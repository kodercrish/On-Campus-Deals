package com.oncampusdeals.gateway.security;

import reactor.core.publisher.Mono;

/** Checks a JWT. If token checking ever changes, only the implementation is replaced. */
public interface TokenVerifier {

    /**
     * Emits the token's user when it is valid and completes empty when it is not
     * (bad signature, expired, wrong issuer, garbage). Fails with
     * {@link TokenUnavailableException} only when the token cannot be checked at all,
     * for example when auth-service is unreachable.
     */
    Mono<VerifiedToken> verify(String token);
}
