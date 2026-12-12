package com.astralis.backend.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "google_accounts")
public class GoogleAccount {
    @Id
    private UUID id;
    @Column(name = "google_sub", nullable = false, length = 128, unique = true)
    private String googleSub;
    @Column(nullable = false, length = 255)
    private String email;
    @Column(name = "display_name", length = 160)
    private String displayName;
    @Column(name = "avatar_url")
    private String avatarUrl;
    @Column(nullable = false)
    private Instant createdAt;
    @Column(nullable = false)
    private Instant lastLoginAt;

    protected GoogleAccount() {}

    public GoogleAccount(String googleSub, String email, String displayName, String avatarUrl, Instant now) {
        this.id = UUID.randomUUID();
        this.googleSub = googleSub;
        this.email = email;
        this.displayName = displayName;
        this.avatarUrl = avatarUrl;
        this.createdAt = now;
        this.lastLoginAt = now;
    }

    public UUID id() { return id; }
    public String googleSub() { return googleSub; }
    public String email() { return email; }
    public String displayName() { return displayName; }
    public String avatarUrl() { return avatarUrl; }

    public void touchLogin(String email, String displayName, String avatarUrl, Instant now) {
        this.email = email;
        this.displayName = displayName;
        this.avatarUrl = avatarUrl;
        this.lastLoginAt = now;
    }
}
