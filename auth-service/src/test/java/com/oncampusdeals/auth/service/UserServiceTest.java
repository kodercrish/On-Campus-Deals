package com.oncampusdeals.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.oncampusdeals.auth.common.ApiException;
import com.oncampusdeals.auth.dto.UserSummary;
import com.oncampusdeals.auth.dto.VerifiedIdentity;
import com.oncampusdeals.auth.entity.AuthIdentity;
import com.oncampusdeals.auth.entity.User;
import com.oncampusdeals.auth.repository.AuthIdentityRepository;
import com.oncampusdeals.auth.repository.UserRepository;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC);

    @Mock
    private UserRepository users;
    @Mock
    private AuthIdentityRepository identities;

    private UserService service() {
        return new UserService(users, identities, clock);
    }

    @Test
    void firstSignInCreatesTheUserAndLinksTheIdentity() {
        VerifiedIdentity identity = new VerifiedIdentity("microsoft", "oid-1", "Asha@Campus.edu", "Asha");
        when(identities.findByProviderAndExternalId("microsoft", "oid-1")).thenReturn(Optional.empty());
        when(users.findByEmail("asha@campus.edu")).thenReturn(Optional.empty());
        when(users.save(any(User.class))).thenAnswer(call -> call.getArgument(0));

        User user = service().provisionOrSync(identity);

        assertThat(user.getEmail()).isEqualTo("asha@campus.edu");   // stored lower-case
        assertThat(user.getName()).isEqualTo("Asha");
        assertThat(user.getRole()).isEqualTo("student");
        ArgumentCaptor<AuthIdentity> saved = ArgumentCaptor.forClass(AuthIdentity.class);
        verify(identities).save(saved.capture());
        assertThat(saved.getValue().getUserId()).isEqualTo(user.getUserId());
        assertThat(saved.getValue().getExternalId()).isEqualTo("oid-1");
    }

    @Test
    void laterSignInRefreshesNameAndEmailWithoutCreatingAnything() {
        User existing = new User("Old Name", "old@campus.edu", Instant.parse("2025-01-01T00:00:00Z"));
        when(identities.findByProviderAndExternalId("microsoft", "oid-1"))
                .thenReturn(Optional.of(new AuthIdentity("microsoft", "oid-1", existing.getUserId(), clock.instant())));
        when(users.findById(existing.getUserId())).thenReturn(Optional.of(existing));

        User user = service().provisionOrSync(new VerifiedIdentity("microsoft", "oid-1", "new@campus.edu", "New Name"));

        assertThat(user).isSameAs(existing);
        assertThat(user.getName()).isEqualTo("New Name");
        assertThat(user.getEmail()).isEqualTo("new@campus.edu");
        assertThat(user.getLastLoginAt()).isEqualTo(clock.instant());
        verify(users, never()).save(any());
        verify(identities, never()).save(any());
    }

    @Test
    void sameEmailThroughANewProviderReusesTheAccount() {
        User existing = new User("Asha", "asha@campus.edu", Instant.parse("2025-01-01T00:00:00Z"));
        when(identities.findByProviderAndExternalId("dev", "asha@campus.edu")).thenReturn(Optional.empty());
        when(users.findByEmail("asha@campus.edu")).thenReturn(Optional.of(existing));

        User user = service().provisionOrSync(new VerifiedIdentity("dev", "asha@campus.edu", "asha@campus.edu", "Asha"));

        assertThat(user).isSameAs(existing);
        verify(users, never()).save(any());
        verify(identities).save(any(AuthIdentity.class));
    }

    @Test
    void getByIdThrowsNotFoundForUnknownUser() {
        UUID id = UUID.randomUUID();
        when(users.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().getById(id))
                .isInstanceOf(ApiException.class)
                .hasMessage("User not found");
    }

    @Test
    void summariesContainOnlyIdAndName() {
        User asha = new User("Asha", "asha@campus.edu", clock.instant());
        when(users.findAllById(List.of(asha.getUserId()))).thenReturn(List.of(asha));

        List<UserSummary> result = service().summaries(List.of(asha.getUserId()));

        assertThat(result).containsExactly(new UserSummary(asha.getUserId(), "Asha"));
    }
}
