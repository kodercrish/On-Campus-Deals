package com.oncampusdeals.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.oncampusdeals.auth.config.AuthConfig;
import com.oncampusdeals.auth.dto.VerifiedIdentity;
import com.oncampusdeals.auth.entity.User;
import com.oncampusdeals.auth.repository.AuthIdentityRepository;
import com.oncampusdeals.auth.repository.UserRepository;

/**
 * Runs the Flyway migration and the sign-in logic against a real PostgreSQL.
 * Skipped automatically on machines without Docker.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Import({ UserService.class, AuthConfig.class })
class UserPersistenceTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private UserService service;
    @Autowired
    private UserRepository users;
    @Autowired
    private AuthIdentityRepository identities;

    @Test
    void secondSignInReusesTheSameUser() {
        VerifiedIdentity identity = new VerifiedIdentity("microsoft", "oid-42", "Asha@Campus.edu", "Asha");

        User first = service.provisionOrSync(identity);
        User second = service.provisionOrSync(new VerifiedIdentity("microsoft", "oid-42", "asha@campus.edu", "Asha K"));

        assertThat(second.getUserId()).isEqualTo(first.getUserId());
        assertThat(users.count()).isEqualTo(1);
        assertThat(identities.count()).isEqualTo(1);
        assertThat(users.findByEmail("asha@campus.edu")).get().extracting(User::getName).isEqualTo("Asha K");
    }
}
