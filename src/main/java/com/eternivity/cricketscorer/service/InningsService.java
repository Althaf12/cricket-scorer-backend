package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.dto.InningsDto;
import com.eternivity.cricketscorer.exception.BadRequestException;
import com.eternivity.cricketscorer.exception.ResourceNotFoundException;
import com.eternivity.cricketscorer.model.Innings;
import com.eternivity.cricketscorer.model.Match;
import com.eternivity.cricketscorer.repository.InningsRepository;
import com.eternivity.cricketscorer.repository.MatchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class InningsService {

    private final InningsRepository inningsRepository;
    private final MatchRepository matchRepository;

    public InningsService(InningsRepository inningsRepository, MatchRepository matchRepository) {
        this.inningsRepository = inningsRepository;
        this.matchRepository = matchRepository;
    }

    public List<InningsDto.Response> list(UUID matchId) {
        return inningsRepository.findByMatch_IdOrderByInningsNumberAsc(matchId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public InningsDto.Response create(UUID matchId, InningsDto.Request request) {
        Match match = matchRepository.findByIdAndDeletedFalse(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match", "id", matchId));
        if (request == null || request.getBattingTeamId() == null || request.getBowlingTeamId() == null
                || request.getInningsNumber() == null) {
            throw new BadRequestException("battingTeamId, bowlingTeamId and inningsNumber are required");
        }
        if (inningsRepository.findByMatch_IdAndInningsNumber(matchId, request.getInningsNumber()).isPresent()) {
            throw new BadRequestException("Innings already exists for this innings number");
        }
        Innings innings = new Innings();
        innings.setMatch(match);
        innings.setBattingTeamId(request.getBattingTeamId());
        innings.setBowlingTeamId(request.getBowlingTeamId());
        innings.setInningsNumber(request.getInningsNumber());
        innings.setStatus(request.getStatus() == null ? "NOT_STARTED" : request.getStatus());
        innings.setTarget(request.getTarget());
        return toResponse(inningsRepository.save(innings));
    }

    public InningsDto.Response toResponse(Innings innings) {
        InningsDto.Response response = new InningsDto.Response();
        response.setId(innings.getId());
        response.setMatchId(innings.getMatch().getId());
        response.setBattingTeamId(innings.getBattingTeamId());
        response.setBowlingTeamId(innings.getBowlingTeamId());
        response.setInningsNumber(innings.getInningsNumber());
        response.setStatus(innings.getStatus());
        response.setTotalRuns(innings.getTotalRuns());
        response.setWicketsLost(innings.getWicketsLost());
        response.setLegalBalls(innings.getLegalBalls());
        response.setTarget(innings.getTarget());
        response.setCreatedAt(innings.getCreatedAt());
        response.setUpdatedAt(innings.getUpdatedAt());
        return response;
    }
}
