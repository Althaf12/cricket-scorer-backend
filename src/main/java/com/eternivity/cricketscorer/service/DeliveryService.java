package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.dto.DeliveryDto;
import com.eternivity.cricketscorer.exception.BadRequestException;
import com.eternivity.cricketscorer.exception.AccessDeniedException;
import com.eternivity.cricketscorer.exception.ResourceNotFoundException;
import com.eternivity.cricketscorer.exception.VersionConflictException;
import com.eternivity.cricketscorer.model.Delivery;
import com.eternivity.cricketscorer.model.Match;
import com.eternivity.cricketscorer.repository.DeliveryRepository;
import com.eternivity.cricketscorer.repository.MatchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class DeliveryService {

    private final DeliveryRepository deliveryRepository;
    private final MatchRepository matchRepository;
    private final LiveUpdateService liveUpdateService;

    public DeliveryService(DeliveryRepository deliveryRepository,
                           MatchRepository matchRepository,
                           LiveUpdateService liveUpdateService) {
        this.deliveryRepository = deliveryRepository;
        this.matchRepository = matchRepository;
        this.liveUpdateService = liveUpdateService;
    }

    public List<DeliveryDto.Response> history(UUID matchId) {
        return deliveryRepository.findByMatchIdOrderBySequenceNumberAsc(matchId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public DeliveryDto.Response add(String ownerId, DeliveryDto.Request request) {
        validate(request);
        var existing = deliveryRepository.findByEventId(request.getEventId());
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        Match match = matchRepository.findByIdAndDeletedFalse(request.getMatchId())
                .orElseThrow(() -> new ResourceNotFoundException("Match", "id", request.getMatchId()));
        if (match.getOwnerId() != null && !match.getOwnerId().equals(ownerId)) {
            throw new AccessDeniedException("You do not own this match");
        }
        if (request.getExpectedMatchVersion() == null || request.getExpectedMatchVersion() != match.getVersion()) {
            throw new VersionConflictException("Expected match version does not match current version");
        }

        long nextSequence = deliveryRepository.countByInningsId(request.getInningsId()) + 1;
        if (request.getSequenceNumber() == null || request.getSequenceNumber().longValue() != nextSequence) {
            throw new VersionConflictException("Delivery sequence is stale or out of order");
        }

        Delivery delivery = new Delivery();
        apply(delivery, request);
        match.setVersion(match.getVersion() + 1);
        matchRepository.save(match);
        DeliveryDto.Response response = toResponse(deliveryRepository.save(delivery));
        liveUpdateService.broadcast(match.getId(), history(match.getId()));
        return response;
    }

    @Transactional
    public void delete(String ownerId, UUID matchId, UUID deliveryId) {
        Match match = matchRepository.findByIdAndDeletedFalse(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match", "id", matchId));
        if (match.getOwnerId() != null && !match.getOwnerId().equals(ownerId)) {
            throw new AccessDeniedException("You do not own this match");
        }
        Delivery delivery = deliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery", "id", deliveryId));
        if (!delivery.getMatchId().equals(matchId)) {
            throw new BadRequestException("Delivery does not belong to match");
        }
        deliveryRepository.delete(delivery);
        match.setVersion(match.getVersion() + 1);
        matchRepository.save(match);
        liveUpdateService.broadcast(match.getId(), history(match.getId()));
    }

    @Transactional
    public DeliveryDto.Response edit(String ownerId, UUID matchId, UUID deliveryId, DeliveryDto.Request request) {
        validate(request);
        Match match = matchRepository.findByIdAndDeletedFalse(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match", "id", matchId));
        if (match.getOwnerId() != null && !match.getOwnerId().equals(ownerId)) {
            throw new AccessDeniedException("You do not own this match");
        }
        Delivery delivery = deliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery", "id", deliveryId));
        if (!delivery.getMatchId().equals(matchId)) {
            throw new BadRequestException("Delivery does not belong to match");
        }
        apply(delivery, request);
        match.setVersion(match.getVersion() + 1);
        matchRepository.save(match);
        DeliveryDto.Response response = toResponse(deliveryRepository.save(delivery));
        liveUpdateService.broadcast(match.getId(), history(match.getId()));
        return response;
    }

    @Transactional
    public DeliveryDto.Response undoLast(String ownerId, UUID matchId) {
        Match match = matchRepository.findByIdAndDeletedFalse(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match", "id", matchId));
        if (match.getOwnerId() != null && !match.getOwnerId().equals(ownerId)) {
            throw new AccessDeniedException("You do not own this match");
        }
        List<Delivery> deliveries = deliveryRepository.findByMatchIdOrderBySequenceNumberAsc(matchId);
        if (deliveries.isEmpty()) {
            throw new BadRequestException("No deliveries to undo");
        }
        Delivery last = deliveries.get(deliveries.size() - 1);
        DeliveryDto.Response response = toResponse(last);
        deliveryRepository.delete(last);
        match.setVersion(match.getVersion() + 1);
        matchRepository.save(match);
        liveUpdateService.broadcast(match.getId(), history(match.getId()));
        return response;
    }

    private void validate(DeliveryDto.Request request) {
        if (request == null) throw new BadRequestException("Request body is required");
        if (request.getEventId() == null || request.getMatchId() == null || request.getInningsId() == null) {
            throw new BadRequestException("eventId, matchId and inningsId are required");
        }
        if (request.getStrikerId() == null || request.getNonStrikerId() == null || request.getBowlerId() == null) {
            throw new BadRequestException("strikerId, nonStrikerId and bowlerId are required");
        }
        if (request.getBatterRuns() == null || request.getBatterRuns() < 0 || request.getBatterRuns() > 6) {
            throw new BadRequestException("batterRuns must be between 0 and 6");
        }
        if (request.getExtraRuns() == null || request.getExtraRuns() < 0) {
            throw new BadRequestException("extraRuns must be non-negative");
        }
        if (request.getOverNumber() == null || request.getOverNumber() < 0) {
            throw new BadRequestException("overNumber must be non-negative");
        }
        String extra = request.getExtraType() == null ? "NONE" : request.getExtraType();
        if (!List.of("NONE", "WIDE", "NO_BALL", "BYE", "LEG_BYE", "PENALTY").contains(extra)) {
            throw new BadRequestException("Invalid extraType");
        }
    }

    private void apply(Delivery delivery, DeliveryDto.Request request) {
        delivery.setEventId(request.getEventId());
        delivery.setMatchId(request.getMatchId());
        delivery.setInningsId(request.getInningsId());
        delivery.setSequenceNumber(request.getSequenceNumber());
        delivery.setOverNumber(request.getOverNumber());
        delivery.setStrikerId(request.getStrikerId());
        delivery.setNonStrikerId(request.getNonStrikerId());
        delivery.setBowlerId(request.getBowlerId());
        delivery.setBatterRuns(request.getBatterRuns());
        delivery.setExtraType(request.getExtraType() == null ? "NONE" : request.getExtraType());
        delivery.setExtraRuns(request.getExtraRuns());
        delivery.setPenaltyRuns(request.getPenaltyRuns() == null ? 0 : request.getPenaltyRuns());
        delivery.setWicket(request.getWicket() != null && request.getWicket());
        delivery.setDismissalType(request.getDismissalType());
        delivery.setDismissedPlayerId(request.getDismissedPlayerId());
        delivery.setFielderId(request.getFielderId());
        delivery.setCommentary(request.getCommentary());
        delivery.setEventVersion(request.getEventVersion() == null ? 1 : request.getEventVersion());
    }

    public DeliveryDto.Response toResponse(Delivery delivery) {
        DeliveryDto.Response response = new DeliveryDto.Response();
        response.setId(delivery.getId());
        response.setEventId(delivery.getEventId());
        response.setMatchId(delivery.getMatchId());
        response.setInningsId(delivery.getInningsId());
        response.setSequenceNumber(delivery.getSequenceNumber());
        response.setOverNumber(delivery.getOverNumber());
        response.setStrikerId(delivery.getStrikerId());
        response.setNonStrikerId(delivery.getNonStrikerId());
        response.setBowlerId(delivery.getBowlerId());
        response.setBatterRuns(delivery.getBatterRuns());
        response.setExtraType(delivery.getExtraType());
        response.setExtraRuns(delivery.getExtraRuns());
        response.setPenaltyRuns(delivery.getPenaltyRuns());
        response.setWicket(delivery.isWicket());
        response.setDismissalType(delivery.getDismissalType());
        response.setDismissedPlayerId(delivery.getDismissedPlayerId());
        response.setFielderId(delivery.getFielderId());
        response.setCommentary(delivery.getCommentary());
        response.setEventVersion(delivery.getEventVersion());
        response.setTimestamp(delivery.getTimestamp());
        response.setCreatedAt(delivery.getCreatedAt());
        response.setUpdatedAt(delivery.getUpdatedAt());
        return response;
    }
}
