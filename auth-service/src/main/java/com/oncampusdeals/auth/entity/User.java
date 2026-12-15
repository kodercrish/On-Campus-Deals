package com.oncampusdeals.auth.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class User {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    private String name;
    private String email;
    private String role;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    /** BCrypt hash; null for accounts that sign in through another provider. */
    @Column(name = "password_hash")
    private String passwordHash;

    protected User() {
        // for JPA
    }

    public User(String name, String email, Instant now) {
        this.userId = UUID.randomUUID();
        this.name = name;
        this.email = email;
        this.role = "student";
        this.createdAt = now;
        this.lastLoginAt = now;
    }

    /** Called on every sign-in: keeps name and email in step with the provider. */
    public void recordLogin(String name, String email, Instant now) {
        this.name = name;
        this.email = email;
        this.lastLoginAt = now;
    }

    /** Sets or replaces the password (already hashed). */
    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    /** A sign-in with the password: only the time changes. */
    public void recordLogin(Instant now) {
        this.lastLoginAt = now;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getRole() {
        return role;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }
}
