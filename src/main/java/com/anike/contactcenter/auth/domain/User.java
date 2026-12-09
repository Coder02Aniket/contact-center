package com.anike.contactcenter.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "users")
public class User {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false, length = 320)
    private String email;

    @Column(name = "display_name", nullable = false, length = 80)
    private String displayName;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected User() {
        // Required by JPA.
    }

    private User(UUID id, String email, String passwordHash, Role role, String displayName) {
        this.id = Objects.requireNonNull(id, "id");
        this.email = normalizeEmail(email);
        this.displayName = normalizeDisplayName(displayName, this.email);
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
        this.role = Objects.requireNonNull(role, "role");
    }

    public static User register(String email, String passwordHash, Role role, String displayName) {
        return new User(UUID.randomUUID(), email, passwordHash, role, displayName);
    }

    /**
     * Single normalization point for display names, mirroring normalizeEmail. When no
     * name is supplied it falls back to the email local part, so the column can stay
     * NOT NULL and no caller has to handle a missing name.
     */
    public static String normalizeDisplayName(String displayName, String normalizedEmail) {
        if (displayName != null && !displayName.isBlank()) {
            String trimmed = displayName.trim();
            if (trimmed.length() > 80) {
                throw new IllegalArgumentException("display name must be at most 80 characters");
            }
            return trimmed;
        }
        int at = normalizedEmail.indexOf('@');
        String localPart = at < 0 ? normalizedEmail : normalizedEmail.substring(0, at);
        return localPart.length() <= 80 ? localPart : localPart.substring(0, 80);
    }

    /**
     * Single normalization point for email addresses. The unique index in V1 is on
     * lower(email), so every writer has to go through this to stay consistent.
     */
    public static String normalizeEmail(String email) {
        return Objects.requireNonNull(email, "email").trim().toLowerCase(Locale.ROOT);
    }

    public void changePasswordHash(String passwordHash) {
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof User user && id.equals(user.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
