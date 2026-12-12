package com.astralis.backend.config;

import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class RequestLimits {
    record Policy(String route, int ip, int visitor) {}
    private record Key(String route, String subject, boolean visitor) {}
    private static final Map<String, Policy> POLICIES = Map.of(
            "POST /api/v1/contact", new Policy("contact", 20, 3),
            "GET /api/v1/location/search", new Policy("search", 240, 60),
            "POST /api/v1/auth/google", new Policy("google", 40, 10),
            "GET /api/v1/muhurat/finder", new Policy("finder", 60, 12));
    private final Map<Key, Integer> counts = new HashMap<>();
    private final Clock clock;
    private long minute = Long.MIN_VALUE;

    public RequestLimits(Clock clock) { this.clock = clock; }

    Policy policy(HttpServletRequest request) {
        return POLICIES.get(request.getMethod() + " " + request.getRequestURI().substring(request.getContextPath().length()));
    }

    synchronized boolean allow(Policy policy, String subject, boolean visitor) {
        long current = Math.floorDiv(clock.instant().getEpochSecond(), 60);
        if (minute != current) {
            counts.clear();
            minute = current;
        }
        var key = new Key(policy.route(), subject, visitor);
        int used = counts.getOrDefault(key, 0);
        if (used >= (visitor ? policy.visitor() : policy.ip()) || (used == 0 && counts.size() >= 30_000)) return false;
        counts.put(key, used + 1);
        return true;
    }

    void reject(HttpServletResponse response) throws IOException {
        response.setStatus(429);
        response.setHeader("Retry-After", Long.toString(60 - Math.floorMod(clock.instant().getEpochSecond(), 60)));
        response.setHeader("Cache-Control", "no-store");
        response.setContentType("application/problem+json");
        response.getWriter().write("""
                {"title":"Too Many Requests","status":429,"detail":"Too many requests. Try again in a minute."}
                """);
    }
}
