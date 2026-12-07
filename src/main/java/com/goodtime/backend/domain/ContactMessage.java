package com.goodtime.backend.domain;

import jakarta.persistence.*;
import java.time.Instant;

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
    @Column(length = 64)
    private String visitorToken;
    @Column(nullable = false)
    private Instant createdAt;

    protected ContactMessage() {}

    public ContactMessage(String email, String message, String token, Instant now) {
        this.email = email;
        this.message = message;
        visitorToken = token;
        createdAt = now;
    }

    public Long id() { return id; }
}
