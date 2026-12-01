package com.oncampusdeals.auth.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Links a user to an account at a login provider (v1: provider "microsoft", external id = Entra oid). */
@Entity
@Table(name = "auth_identities")
public class AuthIdentity {

    @Id
    private UUID id;

    private String provider;

    @Column(name = "external_id")
    private String externalId;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "created_at")
    private Instant createdAt;

    protected AuthIdentity() {
        // for JPA
    }

    public AuthIdentity(String provider, String externalId, UUID userId, Instant now) {
        this.id = UUID.randomUUID();
        this.provider = provider;
        this.externalId = externalId;
        this.userId = userId;
        this.createdAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getProvider() {
        return provider;
    }

    public String getExternalId() {
        return externalId;
    }

    public UUID getUserId() {
        return userId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
