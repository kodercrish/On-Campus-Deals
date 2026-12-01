package com.oncampusdeals.auth.provider;

import java.util.List;

import org.springframework.stereotype.Component;

import com.oncampusdeals.auth.config.AuthProperties;

/** Picks the provider named in config. An unknown name stops the app at startup. */
@Component
public class AuthProviderFactory {

    private final AuthProvider active;

    public AuthProviderFactory(List<AuthProvider> providers, AuthProperties props) {
        this.active = providers.stream()
                .filter(p -> p.name().equals(props.provider()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Unknown auth provider '" + props.provider() + "'. Available: "
                                + providers.stream().map(AuthProvider::name).toList()));
    }

    public AuthProvider active() {
        return active;
    }
}
