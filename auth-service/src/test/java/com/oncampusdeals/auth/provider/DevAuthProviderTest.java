package com.oncampusdeals.auth.provider;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.oncampusdeals.auth.dto.LoginState;
import com.oncampusdeals.auth.dto.VerifiedIdentity;

class DevAuthProviderTest {

    private final DevAuthProvider provider = new DevAuthProvider();
    private final LoginState state = new LoginState("s1", "n1", "v1");

    @Test
    void sendsTheBrowserStraightBackToOurCallbackWithTheHintAsCode() {
        String url = provider.buildAuthorizationUrl(state, "bob+test@campus.dev");

        assertThat(url).isEqualTo("/api/auth/callback?code=bob%2Btest%40campus.dev&state=s1");
    }

    @Test
    void usesADefaultStudentWhenThereIsNoHint() {
        assertThat(provider.buildAuthorizationUrl(state, null)).contains("code=student%40campus.dev");
        assertThat(provider.buildAuthorizationUrl(state, "  ")).contains("code=student%40campus.dev");
    }

    @Test
    void turnsTheCodeBackIntoAnIdentity() {
        VerifiedIdentity identity = provider.handleCallback("Bob@Campus.dev", state);

        assertThat(identity).isEqualTo(new VerifiedIdentity("dev", "bob@campus.dev", "bob@campus.dev", "Bob"));
    }
}
