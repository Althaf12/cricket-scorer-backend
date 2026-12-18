package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.dto.MatchDto;
import com.eternivity.cricketscorer.exception.BadRequestException;
import com.eternivity.cricketscorer.exception.ResourceNotFoundException;
import com.eternivity.cricketscorer.model.Match;
import com.eternivity.cricketscorer.repository.MatchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class MatchService {

    private final MatchRepository matchRepository;

    public MatchService(MatchRepository matchRepository) {
        this.matchRepository = matchRepository;
    }

    public List<MatchDto.Response> list(String ownerId) {
        return matchRepository.findByOwnerIdAndDeletedFalseOrderByCreatedAtDesc(ownerId).stream().map(this::toResponse).toList();
    }

    public MatchDto.Response get(String ownerId, UUID id) {
        return toResponse(matchRepository.findByOwnerIdAndIdAndDeletedFalse(ownerId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Match", "id", id)));
    }

    @Transactional
    public MatchDto.Response create(String ownerId, MatchDto.Request request) {
        if (request == null || request.getTeamAId() == null || request.getTeamBId() == null
                || request.getTeamAId().equals(request.getTeamBId())) {
            throw new BadRequestException("Two different teams are required");
        }
        if (request.getMatchFormat() == null || request.getMatchFormat().isBlank()) {
            throw new BadRequestException("matchFormat is required");
        }
        Match match = new Match();
        match.setOwnerId(ownerId);
        apply(match, request);
        match.setStatus("PLANNED");
        match.setBallsPerOver(request.getBallsPerOver() == null ? 6 : request.getBallsPerOver());
        match.setInningsCount(request.getInningsCount() == null ? 2 : request.getInningsCount());
        match.setAllowTie(request.getAllowTie() == null || request.getAllowTie());
        match.setSuperOverEnabled(request.getSuperOverEnabled() != null && request.getSuperOverEnabled());
        return toResponse(matchRepository.save(match));
    }

    @Transactional
    public MatchDto.Response update(String ownerId, UUID id, MatchDto.Request request) {
        Match match = matchRepository.findByOwnerIdAndIdAndDeletedFalse(ownerId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Match", "id", id));
        if (!"PLANNED".equals(match.getStatus())) {
            throw new BadRequestException("Match configuration can only be changed while PLANNED");
        }
        apply(match, request);
        match.setUpdatedAt(LocalDateTime.now());
        return toResponse(matchRepository.save(match));
    }

    @Transactional
    public MatchDto.Response transition(String ownerId, UUID id, String status) {
        Match match = matchRepository.findByOwnerIdAndIdAndDeletedFalse(ownerId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Match", "id", id));
        String normalized = status == null ? "" : status.toUpperCase();
        if (!List.of("PLANNED", "ONGOING", "PAUSED", "COMPLETED", "ABANDONED", "NO_RESULT").contains(normalized)) {
            throw new BadRequestException("Invalid match status");
        }
        match.setStatus(normalized);
        match.setUpdatedAt(LocalDateTime.now());
        return toResponse(matchRepository.save(match));
    }

    @Transactional
    public void delete(String ownerId, UUID id) {
        Match match = matchRepository.findByOwnerIdAndIdAndDeletedFalse(ownerId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Match", "id", id));
        match.setDeleted(true);
        match.setUpdatedAt(LocalDateTime.now());
        matchRepository.save(match);
    }

    private void apply(Match match, MatchDto.Request request) {
        if (request == null) throw new BadRequestException("Request body is required");
        match.setTeamAId(request.getTeamAId());
        match.setTeamBId(request.getTeamBId());
        match.setTournamentId(request.getTournamentId());
        match.setMatchFormat(request.getMatchFormat());
        match.setOversPerInnings(request.getOversPerInnings());
        match.setPlayersPerTeam(request.getPlayersPerTeam());
        match.setMaxOversPerBowler(request.getMaxOversPerBowler());
        match.setBallsPerOver(request.getBallsPerOver() == null ? 6 : request.getBallsPerOver());
        match.setInningsCount(request.getInningsCount() == null ? 2 : request.getInningsCount());
        match.setAllowTie(request.getAllowTie() == null || request.getAllowTie());
        match.setSuperOverEnabled(request.getSuperOverEnabled() != null && request.getSuperOverEnabled());
        match.setBallType(request.getBallType());
        match.setVenue(request.getVenue());
        match.setMatchDate(request.getMatchDate());
        match.setTossWinnerId(request.getTossWinnerId());
        match.setTossDecision(request.getTossDecision());
    }

    public MatchDto.Response toResponse(Match match) {
        MatchDto.Response response = new MatchDto.Response();
        response.setId(match.getId());
        response.setOwnerId(match.getOwnerId());
        response.setTeamAId(match.getTeamAId());
        response.setTeamBId(match.getTeamBId());
        response.setTournamentId(match.getTournamentId());
        response.setMatchFormat(match.getMatchFormat());
        response.setOversPerInnings(match.getOversPerInnings());
        response.setPlayersPerTeam(match.getPlayersPerTeam());
        response.setMaxOversPerBowler(match.getMaxOversPerBowler());
        response.setBallsPerOver(match.getBallsPerOver());
        response.setInningsCount(match.getInningsCount());
        response.setAllowTie(match.isAllowTie());
        response.setSuperOverEnabled(match.isSuperOverEnabled());
        response.setBallType(match.getBallType());
        response.setVenue(match.getVenue());
        response.setMatchDate(match.getMatchDate());
        response.setTossWinnerId(match.getTossWinnerId());
        response.setTossDecision(match.getTossDecision());
        response.setStatus(match.getStatus());
        response.setCurrentInnings(match.getCurrentInnings());
        response.setCurrentTarget(match.getCurrentTarget());
        response.setMatchResult(match.getMatchResult());
        response.setVersion(match.getVersion());
        response.setCreatedAt(match.getCreatedAt());
        response.setUpdatedAt(match.getUpdatedAt());
        return response;
    }
}
