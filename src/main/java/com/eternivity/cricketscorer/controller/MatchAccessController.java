package com.eternivity.cricketscorer.controller;

import com.eternivity.cricketscorer.security.AuthenticatedUserService;
import com.eternivity.cricketscorer.service.MatchAccessService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/matches")
public class MatchAccessController {

    private final MatchAccessService matchAccessService;
    private final AuthenticatedUserService authenticatedUserService;

    public MatchAccessController(MatchAccessService matchAccessService, AuthenticatedUserService authenticatedUserService) {
        this.matchAccessService = matchAccessService;
        this.authenticatedUserService = authenticatedUserService;
    }

    @PostMapping("/{id}/public-link")
    public ResponseEntity<Map<String, String>> createPublicLink(@PathVariable UUID id) {
        String token = matchAccessService.createPublicLink(authenticatedUserService.getCurrentUserId(), id);
        return ResponseEntity.ok(Map.of("publicToken", token));
    }

    @PostMapping("/{id}/scorer/revoke")
    public ResponseEntity<Void> revokeScorer(@PathVariable UUID id) {
        matchAccessService.revokeScorerAccess(id);
        return ResponseEntity.noContent().build();
    }
}
