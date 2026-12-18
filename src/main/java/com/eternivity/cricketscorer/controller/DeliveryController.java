package com.eternivity.cricketscorer.controller;

import com.eternivity.cricketscorer.dto.DeliveryDto;
import com.eternivity.cricketscorer.security.AuthenticatedUserService;
import com.eternivity.cricketscorer.service.DeliveryService;
import com.eternivity.cricketscorer.service.ScorerLeaseService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/matches/{matchId}/deliveries")
public class DeliveryController {

    private final DeliveryService deliveryService;
    private final AuthenticatedUserService authenticatedUserService;
    private final ScorerLeaseService scorerLeaseService;

    public DeliveryController(DeliveryService deliveryService,
                              AuthenticatedUserService authenticatedUserService,
                              ScorerLeaseService scorerLeaseService) {
        this.deliveryService = deliveryService;
        this.authenticatedUserService = authenticatedUserService;
        this.scorerLeaseService = scorerLeaseService;
    }

    @GetMapping
    public ResponseEntity<List<DeliveryDto.Response>> history(@PathVariable UUID matchId) {
        return ResponseEntity.ok(deliveryService.history(matchId));
    }

    @PostMapping
    public ResponseEntity<DeliveryDto.Response> add(@PathVariable UUID matchId,
                                                     @RequestHeader("X-Scorer-Session") String sessionId,
                                                     @RequestBody DeliveryDto.Request request) {
        scorerLeaseService.requireLease(matchId, sessionId);
        if (request.getMatchId() == null) request.setMatchId(matchId);
        if (!matchId.equals(request.getMatchId())) {
            throw new com.eternivity.cricketscorer.exception.BadRequestException("matchId in path and body must match");
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(deliveryService.add(authenticatedUserService.getCurrentUserId(), request));
    }

    @DeleteMapping("/{deliveryId}")
    public ResponseEntity<Void> delete(@PathVariable UUID matchId,
                                       @PathVariable UUID deliveryId,
                                       @RequestHeader("X-Scorer-Session") String sessionId) {
        scorerLeaseService.requireLease(matchId, sessionId);
        deliveryService.delete(authenticatedUserService.getCurrentUserId(), matchId, deliveryId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{deliveryId}")
    public ResponseEntity<DeliveryDto.Response> edit(@PathVariable UUID matchId,
                                                     @PathVariable UUID deliveryId,
                                                     @RequestHeader("X-Scorer-Session") String sessionId,
                                                     @RequestBody DeliveryDto.Request request) {
        scorerLeaseService.requireLease(matchId, sessionId);
        if (request.getMatchId() == null) request.setMatchId(matchId);
        return ResponseEntity.ok(deliveryService.edit(authenticatedUserService.getCurrentUserId(), matchId, deliveryId, request));
    }

    @PostMapping("/undo")
    public ResponseEntity<DeliveryDto.Response> undoLast(@PathVariable UUID matchId,
                                                         @RequestHeader("X-Scorer-Session") String sessionId) {
        scorerLeaseService.requireLease(matchId, sessionId);
        return ResponseEntity.ok(deliveryService.undoLast(authenticatedUserService.getCurrentUserId(), matchId));
    }
}
