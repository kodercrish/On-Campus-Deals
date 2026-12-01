package com.oncampusdeals.auth.provider;

import com.oncampusdeals.auth.dto.LoginState;
import com.oncampusdeals.auth.dto.VerifiedIdentity;

/**
 * A way to sign in (Microsoft today). This is the plug-in point: adding Google later
 * means writing one more implementation and changing AUTH_PROVIDER.
 */
public interface AuthProvider {

    /** Short name used in config and stored in auth_identities.provider. */
    String name();

    /** Text for the login button. */
    String buttonLabel();

    /** The URL to send the browser to. loginHint is an optional email to prefill. */
    String buildAuthorizationUrl(LoginState loginState, String loginHint);

    /** Called when the browser comes back with a code. Returns who signed in. */
    VerifiedIdentity handleCallback(String code, LoginState loginState);
}
