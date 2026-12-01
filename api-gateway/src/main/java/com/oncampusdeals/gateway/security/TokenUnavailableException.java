package com.oncampusdeals.gateway.security;

/** The token could not be checked (not "the token is bad"): usually auth-service is down. */
public class TokenUnavailableException extends RuntimeException {

    public TokenUnavailableException(Throwable cause) {
        super("Cannot check the token right now", cause);
    }
}
