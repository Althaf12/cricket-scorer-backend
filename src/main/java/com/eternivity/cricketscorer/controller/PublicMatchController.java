package com.eternivity.cricketscorer.controller;

import com.eternivity.cricketscorer.dto.DeliveryDto;
import com.eternivity.cricketscorer.dto.MatchDto;
import com.eternivity.cricketscorer.dto.ScorecardDto;
import com.eternivity.cricketscorer.exception.AccessDeniedException;
import com.eternivity.cricketscorer.model.MatchAccess;
import com.eternivity.cricketscorer.repository.MatchAccessRepository;
import com.eternivity.cricketscorer.repository.MatchRepository;
import com.eternivity.cricketscorer.service.DeliveryService;
import com.eternivity.cricketscorer.service.LiveUpdateService;
import com.eternivity.cricketscorer.service.MatchAccessService;
import com.eternivity.cricketscorer.service.MatchService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequestMapping("/api/public")
public class PublicMatchController {

    private final MatchAccessRepository matchAccessRepository;
    private final MatchRepository matchRepository;
    private final MatchService matchService;
    private final DeliveryService deliveryService;
    private final MatchAccessService matchAccessService;
    private final LiveUpdateService liveUpdateService;

    public PublicMatchController(MatchAccessRepository matchAccessRepository,
                                 MatchRepository matchRepository,
                                 MatchService matchService,
                                 DeliveryService deliveryService,
                                 MatchAccessService matchAccessService,
                                 LiveUpdateService liveUpdateService) {
        this.matchAccessRepository = matchAccessRepository;
        this.matchRepository = matchRepository;
        this.matchService = matchService;
        this.deliveryService = deliveryService;
        this.matchAccessService = matchAccessService;
        this.liveUpdateService = liveUpdateService;
    }

    private MatchAccess authorize(String token) {
        MatchAccess access = matchAccessRepository.findByPublicViewingTokenHash(matchAccessService.hash(token))
                .orElseThrow(() -> new AccessDeniedException("Invalid public viewing token"));
        if (!"ACTIVE".equals(access.getAccessStatus())
                || access.getRevokedAt() != null
                || (access.getExpiresAt() != null && access.getExpiresAt().isBefore(java.time.LocalDateTime.now()))) {
            throw new AccessDeniedException("Public viewing link is inactive or expired");
        }
        return access;
    }

    @GetMapping("/matches/{token}/summary")
    public ResponseEntity<MatchDto.Response> summary(@PathVariable String token) {
        MatchAccess access = authorize(token);
        var match = matchRepository.findByIdAndDeletedFalse(access.getMatch().getId())
                .orElseThrow(() -> new com.eternivity.cricketscorer.exception.ResourceNotFoundException("Match", "id", access.getMatch().getId()));
        return ResponseEntity.ok(matchService.toResponse(match));
    }

    @GetMapping("/matches/{token}/deliveries")
    public ResponseEntity<List<DeliveryDto.Response>> deliveries(@PathVariable String token) {
        MatchAccess access = authorize(token);
        return ResponseEntity.ok(deliveryService.history(access.getMatch().getId()));
    }

    @GetMapping("/matches/{token}/scorecard")
    public ResponseEntity<ScorecardDto> scorecard(@PathVariable String token) {
        MatchAccess access = authorize(token);
        List<DeliveryDto.Response> deliveries = deliveryService.history(access.getMatch().getId());
        int runs = deliveries.stream().mapToInt(delivery ->
                delivery.getBatterRuns() + delivery.getExtraRuns() + (delivery.getPenaltyRuns() == null ? 0 : delivery.getPenaltyRuns())).sum();
        int wickets = (int) deliveries.stream().filter(delivery ->
                Boolean.TRUE.equals(delivery.getWicket())).count();
        int legalBalls = (int) deliveries.stream().filter(delivery ->
                !"WIDE".equals(delivery.getExtraType()) && !"NO_BALL".equals(delivery.getExtraType())).count();
        int extras = deliveries.stream().mapToInt(delivery ->
                "NONE".equals(delivery.getExtraType()) ? 0 : delivery.getExtraRuns()).sum();

        ScorecardDto scorecard = new ScorecardDto();
        scorecard.setRuns(runs);
        scorecard.setWickets(wickets);
        scorecard.setLegalBalls(legalBalls);
        scorecard.setOvers(legalBalls / 6 + (legalBalls % 6) / 10.0);
        scorecard.setExtras(extras);
        scorecard.setRecentDeliveries(deliveries.size() > 20
                ? new java.util.ArrayList<>(deliveries.subList(deliveries.size() - 20, deliveries.size()))
                : new java.util.ArrayList<>(deliveries));
        return ResponseEntity.ok(scorecard);
    }

    @GetMapping("/matches/{token}/stream")
    public SseEmitter stream(@PathVariable String token) {
        MatchAccess access = authorize(token);
        SseEmitter emitter = liveUpdateService.subscribe(access.getMatch().getId());
        try {
            emitter.send(SseEmitter.event()
                    .name("score")
                    .data(deliveryService.history(access.getMatch().getId())));
        } catch (Exception ex) {
            emitter.completeWithError(ex);
        }
        return emitter;
    }
}
