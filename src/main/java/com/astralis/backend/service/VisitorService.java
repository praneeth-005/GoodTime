package com.astralis.backend.service;

import com.astralis.backend.domain.Visitor;
import com.astralis.backend.repository.VisitorRepository;
import java.security.SecureRandom;
import java.time.*;
import java.util.Base64;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VisitorService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9_-]{43}");
    private final VisitorRepository visitors;
    private final Clock clock;

    public VisitorService(VisitorRepository visitors, Clock clock) {
        this.visitors = visitors;
        this.clock = clock;
    }

    @Transactional
    public Visitor session(String token) {
        return session(token, false);
    }

    @Transactional
    public Visitor cookieSession(String token) {
        return session(token, true);
    }

    private Visitor session(String token, boolean signedInOnly) {
        Instant now = clock.instant();
        if (token != null && TOKEN.matcher(token).matches()) {
            var existing = visitors.findByToken(token);
            if (existing.isPresent() && (!signedInOnly || existing.get().googleAccountId() != null)) {
                Visitor visitor = existing.get();
                Instant threshold = now.minus(Duration.ofMinutes(5));
                if (visitor.lastSeenAt().isBefore(threshold)) visitors.touch(visitor.id(), now, threshold);
                return visitor;
            }
        }
        byte[] secret = new byte[32];
        RANDOM.nextBytes(secret);
        return visitors.save(new Visitor(Base64.getUrlEncoder().withoutPadding().encodeToString(secret), now));
    }
}
