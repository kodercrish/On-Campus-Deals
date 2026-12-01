package com.oncampusdeals.auth.exception;

/**
 * Sign-in failed. The code ends up in the login page URL (?error=CODE),
 * so it is short and safe to show.
 */
public class AuthException extends RuntimeException {

    private final String code;

    public AuthException(String code) {
        super(code);
        this.code = code;
    }

    public AuthException(String code, Throwable cause) {
        super(code, cause);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
