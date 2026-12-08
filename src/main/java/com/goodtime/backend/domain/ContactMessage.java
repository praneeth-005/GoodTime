package com.goodtime.backend.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "contact_messages")
public class ContactMessage {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 255)
    private String email;
    @Column(nullable = false, columnDefinition = "text")
    private String message;
    private UUID visitorId;
    @Column(nullable = false)
    private Instant createdAt;

    protected ContactMessage() {}

    public ContactMessage(String email, String message, UUID visitorId, Instant now) {
        this.email = email;
        this.message = message;
        this.visitorId = visitorId;
        createdAt = now;
    }

    public Long id() { return id; }
}
