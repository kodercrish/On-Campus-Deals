package com.oncampusdeals.marketplace;

import java.io.IOException;

import org.springframework.test.context.DynamicPropertyRegistry;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

/**
 * One real PostgreSQL for all repository tests, started from the JVM (no Docker needed).
 * Each test class points Spring at it with {@link #connect}; Flyway then runs our migration.
 */
public final class EmbeddedDb {

    private static EmbeddedPostgres postgres;

    private EmbeddedDb() {
    }

    private static synchronized EmbeddedPostgres get() {
        if (postgres == null) {
            try {
                postgres = EmbeddedPostgres.start();
            } catch (IOException e) {
                throw new IllegalStateException("Could not start the test database", e);
            }
        }
        return postgres;
    }

    public static void connect(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> get().getJdbcUrl("postgres", "postgres"));
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
    }
}
