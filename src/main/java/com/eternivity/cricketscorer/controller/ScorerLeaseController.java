package com.eternivity.cricketscorer.controller;

import com.eternivity.cricketscorer.security.AuthenticatedUserService;
import com.eternivity.cricketscorer.service.ScorerLeaseService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/matches/{matchId}/scorer")
public class ScorerLeaseController {

    private final ScorerLeaseService leaseService;
    private final AuthenticatedUserService authenticatedUserService;

    public ScorerLeaseController(ScorerLeaseService leaseService,
                                 AuthenticatedUserService authenticatedUserService) {
        this.leaseService = leaseService;
        this.authenticatedUserService = authenticatedUserService;
    }

    @PostMapping("/lease")
    public ResponseEntity<Map<String, Object>> acquire(@PathVariable UUID matchId,
                                                       @RequestHeader(value = "X-Scorer-Credential", required = false) String credential) {
        return ResponseEntity.ok(leaseService.acquire(matchId,
                authenticatedUserService.getCurrentUserId(), credential));
    }

    @PostMapping("/heartbeat")
    public ResponseEntity<Void> heartbeat(@PathVariable UUID matchId, @RequestParam String sessionId) {
        leaseService.heartbeat(matchId, sessionId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/release")
    public ResponseEntity<Void> release(@PathVariable UUID matchId, @RequestParam String sessionId) {
        leaseService.release(matchId, sessionId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/handover")
    public ResponseEntity<Map<String, Object>> handover(@PathVariable UUID matchId,
                                                        @RequestParam String sessionId) {
        return ResponseEntity.ok(leaseService.handover(matchId, sessionId,
                authenticatedUserService.getCurrentUserId()));
    }
}
