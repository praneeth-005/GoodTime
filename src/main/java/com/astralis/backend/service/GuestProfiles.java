package com.astralis.backend.service;

import com.astralis.backend.domain.UserProfile;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class GuestProfiles {
    record Snapshot(UUID active, List<UserProfile> profiles) {
        static final Snapshot EMPTY = new Snapshot(null, List.of());
    }

    private record Entry(Snapshot data, Instant expires) {}
    private final ConcurrentHashMap<UUID, Entry> sessions = new ConcurrentHashMap<>();
    private final Clock clock;

    public GuestProfiles(Clock clock) { this.clock = clock; }

    Snapshot get(UUID visitor) {
        Instant now = clock.instant();
        var entry = sessions.computeIfPresent(visitor, (id, current) -> current.expires().isAfter(now)
                ? new Entry(current.data(), now.plus(Duration.ofHours(24))) : null);
        return entry == null ? Snapshot.EMPTY : entry.data();
    }

    void save(UUID visitor, UUID active, List<UserProfile> profiles) {
        if (profiles.isEmpty()) sessions.remove(visitor);
        else sessions.put(visitor, new Entry(new Snapshot(active, List.copyOf(profiles)), clock.instant().plus(Duration.ofHours(24))));
    }

    Snapshot take(UUID visitor) {
        var entry = sessions.remove(visitor);
        return entry == null || !entry.expires().isAfter(clock.instant()) ? Snapshot.EMPTY : entry.data();
    }

    void restore(UUID visitor, Snapshot snapshot) {
        if (!snapshot.profiles().isEmpty()) {
            sessions.putIfAbsent(visitor, new Entry(snapshot, clock.instant().plus(Duration.ofHours(24))));
        }
    }

    @Scheduled(fixedDelay = 300_000)
    void expire() {
        Instant now = clock.instant();
        sessions.entrySet().removeIf(entry -> !entry.getValue().expires().isAfter(now));
    }
}
