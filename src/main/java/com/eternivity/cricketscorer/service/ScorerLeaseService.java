package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.exception.ResourceNotFoundException;
import com.eternivity.cricketscorer.exception.VersionConflictException;
import com.eternivity.cricketscorer.repository.MatchRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Makes sure only one device scores a match at a time. Held in memory, so a restart simply
 * lets the scorer claim the match again.
 */
@Service
public class ScorerLeaseService {

    public static final Duration LENGTH = Duration.ofSeconds(90);

    public record Lease(String sessionId, long leaseSeconds) {}

    private record Held(String ownerId, String sessionId, Instant expiresAt) {
        boolean active() {
            return expiresAt.isAfter(Instant.now());
        }
    }

    private final MatchRepository matches;
    private final Map<UUID, Held> leases = new ConcurrentHashMap<>();

    public ScorerLeaseService(MatchRepository matches) {
        this.matches = matches;
    }

    /** takeOver lets the owner move scoring to this device while another one still holds the match. */
    public Lease acquire(String ownerId, UUID matchId, boolean takeOver) {
        if (matches.findByOwnerIdAndIdAndDeletedFalse(ownerId, matchId).isEmpty()) {
            throw new ResourceNotFoundException("Match", "id", matchId);
        }
        String sessionId = UUID.randomUUID().toString();
        leases.compute(matchId, (id, held) -> {
            if (held != null && held.active() && !takeOver) {
                throw new VersionConflictException("This match is being scored on another device");
            }
            return new Held(ownerId, sessionId, Instant.now().plus(LENGTH));
        });
        return new Lease(sessionId, LENGTH.toSeconds());
    }

    /** Checks the caller still holds the match, and extends the hold. */
    public void renew(String ownerId, UUID matchId, String sessionId) {
        leases.compute(matchId, (id, held) -> {
            if (held == null || !held.active() || !held.ownerId().equals(ownerId) || !held.sessionId().equals(sessionId)) {
                throw new VersionConflictException("This device is no longer scoring the match");
            }
            return new Held(ownerId, sessionId, Instant.now().plus(LENGTH));
        });
    }

    @Scheduled(fixedRate = 300_000)
    void removeExpired() {
        leases.values().removeIf(held -> !held.active());
    }
}
