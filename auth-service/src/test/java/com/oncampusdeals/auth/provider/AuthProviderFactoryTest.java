package com.oncampusdeals.auth.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.oncampusdeals.auth.TestData;
import com.oncampusdeals.auth.dto.LoginState;
import com.oncampusdeals.auth.dto.VerifiedIdentity;

class AuthProviderFactoryTest {

    @Test
    void returnsTheProviderNamedInConfig() {
        AuthProvider microsoft = named("microsoft");
        AuthProvider dev = named("dev");

        AuthProviderFactory factory = new AuthProviderFactory(List.of(microsoft, dev), TestData.props("dev"));

        assertThat(factory.active()).isSameAs(dev);
    }

    @Test
    void unknownProviderStopsTheAppAtStartup() {
        assertThatThrownBy(() -> new AuthProviderFactory(List.of(named("microsoft")), TestData.props("google")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("google")
                .hasMessageContaining("microsoft");
    }

    private static AuthProvider named(String name) {
        return new AuthProvider() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public String buttonLabel() {
                return name;
            }

            @Override
            public String buildAuthorizationUrl(LoginState loginState, String loginHint) {
                return "";
            }

            @Override
            public VerifiedIdentity handleCallback(String code, LoginState loginState) {
                return null;
            }
        };
    }
}
