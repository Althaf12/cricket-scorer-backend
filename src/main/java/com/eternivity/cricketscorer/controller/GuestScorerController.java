package com.eternivity.cricketscorer.controller;

import com.eternivity.cricketscorer.dto.DeliveryDto;
import com.eternivity.cricketscorer.exception.AccessDeniedException;
import com.eternivity.cricketscorer.model.MatchAccess;
import com.eternivity.cricketscorer.repository.MatchAccessRepository;
import com.eternivity.cricketscorer.service.DeliveryService;
import com.eternivity.cricketscorer.service.MatchAccessService;
import com.eternivity.cricketscorer.service.ScorerLeaseService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/guest/matches/{matchId}")
public class GuestScorerController {

    private final MatchAccessRepository matchAccessRepository;
    private final MatchAccessService matchAccessService;
    private final DeliveryService deliveryService;
    private final ScorerLeaseService scorerLeaseService;

    public GuestScorerController(MatchAccessRepository matchAccessRepository,
                                 MatchAccessService matchAccessService,
                                 DeliveryService deliveryService,
                                 ScorerLeaseService scorerLeaseService) {
        this.matchAccessRepository = matchAccessRepository;
        this.matchAccessService = matchAccessService;
        this.deliveryService = deliveryService;
        this.scorerLeaseService = scorerLeaseService;
    }

    private void authorize(UUID matchId, String credential) {
        if (credential == null || credential.isBlank()) throw new AccessDeniedException("Scorer credential is required");
        MatchAccess access = matchAccessRepository.findByMatch_Id(matchId)
                .orElseThrow(() -> new AccessDeniedException("Scorer access is not configured"));
        if (access.getScorerCredentialHash() == null
                || !access.getScorerCredentialHash().equals(matchAccessService.hash(credential))) {
            throw new AccessDeniedException("Invalid scorer credential");
        }
    }

    @PostMapping("/deliveries")
    public ResponseEntity<DeliveryDto.Response> add(@PathVariable UUID matchId,
                                                     @RequestHeader("X-Scorer-Credential") String credential,
                                                     @RequestHeader("X-Scorer-Session") String sessionId,
                                                     @RequestBody DeliveryDto.Request request) {
        authorize(matchId, credential);
        scorerLeaseService.requireLease(matchId, sessionId);
        if (request.getMatchId() == null) request.setMatchId(matchId);
        if (!matchId.equals(request.getMatchId())) throw new IllegalArgumentException("Match ID mismatch");
        return ResponseEntity.status(201).body(deliveryService.add(null, request));
    }
}
