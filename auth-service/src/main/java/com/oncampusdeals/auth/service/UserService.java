package com.oncampusdeals.auth.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.oncampusdeals.auth.common.ApiException;
import com.oncampusdeals.auth.dto.UserSummary;
import com.oncampusdeals.auth.dto.VerifiedIdentity;
import com.oncampusdeals.auth.entity.AuthIdentity;
import com.oncampusdeals.auth.entity.User;
import com.oncampusdeals.auth.repository.AuthIdentityRepository;
import com.oncampusdeals.auth.repository.UserRepository;

@Service
public class UserService {

    private final UserRepository users;
    private final AuthIdentityRepository identities;
    private final Clock clock;

    public UserService(UserRepository users, AuthIdentityRepository identities, Clock clock) {
        this.users = users;
        this.identities = identities;
        this.clock = clock;
    }

    /** First sign-in creates the account; later sign-ins refresh name and email. */
    @Transactional
    public User provisionOrSync(VerifiedIdentity identity) {
        Instant now = clock.instant();
        String email = identity.email().toLowerCase(Locale.ROOT);

        Optional<AuthIdentity> known = identities.findByProviderAndExternalId(identity.provider(), identity.externalId());
        if (known.isPresent()) {
            User user = users.findById(known.get().getUserId()).orElseThrow();
            user.recordLogin(identity.name(), email, now);
            return user;
        }

        // Same email through a new provider: it is the same person, so reuse the account.
        User user = users.findByEmail(email)
                .map(existing -> {
                    existing.recordLogin(identity.name(), email, now);
                    return existing;
                })
                .orElseGet(() -> users.save(new User(identity.name(), email, now)));
        identities.save(new AuthIdentity(identity.provider(), identity.externalId(), user.getUserId(), now));
        return user;
    }

    @Transactional(readOnly = true)
    public User getById(UUID userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found"));
    }

    /** Names for a batch of ids. Unknown ids are simply left out. */
    @Transactional(readOnly = true)
    public List<UserSummary> summaries(Collection<UUID> ids) {
        return users.findAllById(ids).stream()
                .map(u -> new UserSummary(u.getUserId(), u.getName()))
                .toList();
    }
}
