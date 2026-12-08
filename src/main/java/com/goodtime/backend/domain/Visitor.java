package com.goodtime.backend.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "visitors")
public class Visitor {
    @Id
    private UUID id;
    @Column(name = "visitor_token", nullable = false, length = 64, unique = true)
    private String token;
    private UUID activeProfileId;
    @Column(nullable = false)
    private Instant createdAt;
    @Column(nullable = false)
    private Instant lastSeenAt;
    private UUID googleAccountId;

    protected Visitor() {}

    public Visitor(String token, Instant now) {
        id = UUID.randomUUID();
        this.token = token;
        createdAt = lastSeenAt = now;
    }

    public UUID id() { return id; }
    public String token() { return token; }
    public UUID activeProfileId() { return activeProfileId; }
    public void activate(UUID profileId) { activeProfileId = profileId; }
    public Instant lastSeenAt() { return lastSeenAt; }
    public UUID googleAccountId() { return googleAccountId; }
    public void linkGoogleAccount(UUID accountId) { this.googleAccountId = accountId; }
}
