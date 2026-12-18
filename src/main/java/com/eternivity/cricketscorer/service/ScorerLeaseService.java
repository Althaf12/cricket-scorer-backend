package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.exception.AccessDeniedException;
import com.eternivity.cricketscorer.exception.BadRequestException;
import com.eternivity.cricketscorer.exception.ResourceNotFoundException;
import com.eternivity.cricketscorer.model.MatchAccess;
import com.eternivity.cricketscorer.repository.MatchAccessRepository;
import com.eternivity.cricketscorer.repository.MatchRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ScorerLeaseService {

    private final MatchRepository matchRepository;
    private final MatchAccessRepository matchAccessRepository;
    private final MatchAccessService matchAccessService;
    private final Map<UUID, Lease> leases = new ConcurrentHashMap<>();

    public ScorerLeaseService(MatchRepository matchRepository,
                              MatchAccessRepository matchAccessRepository,
                              MatchAccessService matchAccessService) {
        this.matchRepository = matchRepository;
        this.matchAccessRepository = matchAccessRepository;
        this.matchAccessService = matchAccessService;
    }

    public synchronized Map<String, Object> acquire(UUID matchId, String ownerId, String scorerCredential) {
        var match = matchRepository.findByIdAndDeletedFalse(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match", "id", matchId));
        validateScorer(matchId, match.getOwnerId(), ownerId, scorerCredential);

        Lease existing = leases.get(matchId);
        if (existing != null && existing.expiresAtEpochSeconds > Instant.now().getEpochSecond()) {
            throw new BadRequestException("Match already has an active scorer");
        }

        String sessionId = UUID.randomUUID().toString();
        leases.put(matchId, new Lease(sessionId, ownerId == null ? "guest" : ownerId,
                Instant.now().plusSeconds(90).getEpochSecond()));
        return Map.of("sessionId", sessionId, "leaseSeconds", 90);
    }

    public synchronized void heartbeat(UUID matchId, String sessionId) {
        Lease lease = requireLease(matchId, sessionId);
        lease.expiresAtEpochSeconds = Instant.now().plusSeconds(90).getEpochSecond();
    }

    public synchronized void release(UUID matchId, String sessionId) {
        requireLease(matchId, sessionId);
        leases.remove(matchId);
    }

    public synchronized Map<String, Object> handover(UUID matchId, String currentSessionId, String ownerId) {
        Lease current = requireLease(matchId, currentSessionId);
        if (ownerId == null || !current.principal.equals(ownerId)) {
            throw new com.eternivity.cricketscorer.exception.AccessDeniedException("Only the current authorised scorer owner may hand over");
        }
        String nextSessionId = UUID.randomUUID().toString();
        leases.put(matchId, new Lease(nextSessionId, current.principal,
                Instant.now().plusSeconds(90).getEpochSecond()));
        return Map.of("sessionId", nextSessionId, "leaseSeconds", 90);
    }

    public Lease requireLease(UUID matchId, String sessionId) {
        Lease lease = leases.get(matchId);
        if (lease == null || !lease.sessionId.equals(sessionId)
                || lease.expiresAtEpochSeconds <= Instant.now().getEpochSecond()) {
            throw new AccessDeniedException("Active scorer lease is missing or expired");
        }
        return lease;
    }

    private void validateScorer(UUID matchId, String matchOwnerId, String ownerId, String credential) {
        if (matchOwnerId != null) {
            if (ownerId == null || !matchOwnerId.equals(ownerId)) {
                throw new AccessDeniedException("Only the match owner may acquire scorer access");
            }
            return;
        }
        if (credential == null || credential.isBlank()) {
            throw new AccessDeniedException("Scorer credential is required");
        }
        MatchAccess access = matchAccessRepository.findByMatch_Id(matchId)
                .orElseThrow(() -> new AccessDeniedException("Scorer credential is not configured"));
        if (access.getScorerCredentialHash() == null
                || !access.getScorerCredentialHash().equals(matchAccessService.hash(credential))) {
            throw new AccessDeniedException("Invalid scorer credential");
        }
    }

    public static class Lease {
        private final String sessionId;
        private final String principal;
        private volatile long expiresAtEpochSeconds;

        private Lease(String sessionId, String principal, long expiresAtEpochSeconds) {
            this.sessionId = sessionId;
            this.principal = principal;
            this.expiresAtEpochSeconds = expiresAtEpochSeconds;
        }
    }
}
