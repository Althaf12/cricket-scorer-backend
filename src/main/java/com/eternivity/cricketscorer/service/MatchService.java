package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.dto.MatchRequest;
import com.eternivity.cricketscorer.dto.MatchView;
import com.eternivity.cricketscorer.exception.BadRequestException;
import com.eternivity.cricketscorer.exception.ResourceNotFoundException;
import com.eternivity.cricketscorer.model.*;
import com.eternivity.cricketscorer.repository.*;
import com.eternivity.cricketscorer.util.Constants;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Match setup. Anything that happens once play starts is in ScoringService. */
@Service
public class MatchService {

    private final MatchRepository matches;
    private final MatchPlayerRepository squads;
    private final TeamRepository teams;
    private final PlayerRepository players;
    private final TournamentRepository tournaments;
    private final MatchViewService views;

    public MatchService(MatchRepository matches, MatchPlayerRepository squads, TeamRepository teams,
                        PlayerRepository players, TournamentRepository tournaments, MatchViewService views) {
        this.matches = matches;
        this.squads = squads;
        this.teams = teams;
        this.players = players;
        this.tournaments = tournaments;
        this.views = views;
    }

    @Transactional(readOnly = true)
    public List<MatchView> list(String ownerId) {
        return views.summaries(matches.findByOwnerIdAndDeletedFalseOrderByCreatedAtDesc(ownerId));
    }

    @Transactional(readOnly = true)
    public MatchView get(String ownerId, UUID id) {
        return views.full(owned(ownerId, id));
    }

    @Transactional
    public MatchView create(String ownerId, MatchRequest request, String clientRef) {
        Match match = new Match();
        match.setOwnerId(ownerId);
        match.setStatus("PLANNED");
        match.setClientRef(clientRef);
        match.setQuick(Boolean.TRUE.equals(request.quick()));
        return save(ownerId, match, request);
    }

    @Transactional
    public MatchView update(String ownerId, UUID id, MatchRequest request) {
        Match match = matches.findForUpdate(ownerId, id).orElseThrow(() -> new ResourceNotFoundException("Match", "id", id));
        if (!"PLANNED".equals(match.getStatus())) {
            throw new BadRequestException("A match cannot be changed once play has started");
        }
        if (match.isQuick() != Boolean.TRUE.equals(request.quick())) {
            throw new BadRequestException("A quick match cannot become a full match, or the other way round");
        }
        match.setVersion(match.getVersion() + 1);
        return save(ownerId, match, request);
    }

    @Transactional
    public void delete(String ownerId, UUID id) {
        owned(ownerId, id).setDeleted(true);
    }

    private Match owned(String ownerId, UUID id) {
        return matches.findByOwnerIdAndIdAndDeletedFalse(ownerId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Match", "id", id));
    }

    private MatchView save(String ownerId, Match match, MatchRequest r) {
        if (r.teamAId().equals(r.teamBId())) throw new BadRequestException("Choose two different teams");
        for (UUID team : List.of(r.teamAId(), r.teamBId())) {
            if (teams.findByOwnerIdAndIdAndDeletedFalse(ownerId, team).isEmpty()) {
                throw new ResourceNotFoundException("Team", "id", team);
            }
        }
        if (r.tournamentId() != null
                && tournaments.findByOwnerIdAndIdAndDeletedFalse(ownerId, r.tournamentId()).isEmpty()) {
            throw new ResourceNotFoundException("Tournament", "id", r.tournamentId());
        }
        if (match.isQuick()) {
            if (r.tournamentId() != null) throw new BadRequestException("A quick match cannot be part of a tournament");
            if (!empty(r.teamASquad()) || !empty(r.teamBSquad())) {
                throw new BadRequestException("A quick match has no squads: its players are made up for it");
            }
        }
        Constants.check(r.matchFormat(), Constants.VALID_MATCH_FORMATS, "matchFormat");
        Constants.check(r.ballType(), Constants.VALID_BALL_TYPES, "ballType");
        Constants.check(r.stage(), Constants.VALID_STAGES, "stage");
        Constants.check(r.tossDecision(), Constants.VALID_TOSS_DECISIONS, "tossDecision");
        if ((r.tossWinnerId() == null) != (r.tossDecision() == null)) {
            throw new BadRequestException("The toss needs both a winner and a decision");
        }
        if (r.tossWinnerId() != null && !r.tossWinnerId().equals(r.teamAId()) && !r.tossWinnerId().equals(r.teamBId())) {
            throw new BadRequestException("The toss winner must be one of the two teams");
        }
        match.setTitle(r.title());
        match.setTeamAId(r.teamAId());
        match.setTeamBId(r.teamBId());
        match.setTournamentId(r.tournamentId());
        match.setStage(r.stage());
        match.setMatchNumber(r.matchNumber());
        match.setMatchFormat(r.matchFormat());
        match.setOversPerInnings(r.oversPerInnings());
        match.setPlayersPerTeam(r.playersPerTeam());
        match.setMaxOversPerBowler(match.isQuick() ? null : r.maxOversPerBowler());
        match.setBallsPerOver(Objects.requireNonNullElse(r.ballsPerOver(), 6));
        match.setFreeHitEnabled(!Boolean.FALSE.equals(r.freeHitEnabled()));
        match.setSuperOverEnabled(Boolean.TRUE.equals(r.superOverEnabled()));
        match.setLastManStands(Boolean.TRUE.equals(r.lastManStands()));
        match.setWideRuns(Objects.requireNonNullElse(r.wideRuns(), 1));
        match.setNoBallRuns(Objects.requireNonNullElse(r.noBallRuns(), 1));
        match.setBallType(r.ballType());
        match.setVenue(r.venue());
        match.setMatchDate(r.matchDate());
        match.setTossWinnerId(r.tossWinnerId());
        match.setTossDecision(r.tossDecision());
        matches.saveAndFlush(match);

        squads.deleteAllInBatch(squads.findByMatchIdOrderByBattingOrderAsc(match.getId()));
        List<MatchPlayer> chosen = new ArrayList<>();
        chosen.addAll(squad(ownerId, match, r.teamAId(), r.teamASquad()));
        chosen.addAll(squad(ownerId, match, r.teamBId(), r.teamBSquad()));
        if (chosen.stream().map(MatchPlayer::getPlayerId).distinct().count() != chosen.size()) {
            throw new BadRequestException("A player can only be picked once, for one side");
        }
        squads.saveAllAndFlush(chosen);
        return views.full(match);
    }

    private static boolean empty(List<?> list) {
        return list == null || list.isEmpty();
    }

    private List<MatchPlayer> squad(String ownerId, Match match, UUID teamId, List<MatchRequest.SquadEntry> entries) {
        if (entries == null || entries.isEmpty()) return List.of();
        long playing = entries.stream().filter(e -> !e.substitute()).count();
        if (playing != match.getPlayersPerTeam()) {
            throw new BadRequestException("Each side needs exactly " + match.getPlayersPerTeam() + " players");
        }
        if (entries.stream().filter(MatchRequest.SquadEntry::captain).count() > 1
                || entries.stream().filter(MatchRequest.SquadEntry::keeper).count() > 1) {
            throw new BadRequestException("A side can have only one captain and one wicketkeeper");
        }
        Map<UUID, Player> known = players.findByOwnerIdAndIdInAndDeletedFalse(ownerId,
                        entries.stream().map(MatchRequest.SquadEntry::playerId).toList())
                .stream().collect(Collectors.toMap(Player::getId, Function.identity()));
        List<MatchPlayer> squad = new ArrayList<>();
        for (MatchRequest.SquadEntry e : entries) {
            Player player = known.get(e.playerId());
            if (player == null) throw new ResourceNotFoundException("Player", "id", e.playerId());
            String name = MatchViewService.shownName(player);
            squad.add(new MatchPlayer(null, match.getId(), teamId, player.getId(), name, squad.size() + 1,
                    e.captain(), e.keeper(), e.substitute()));
        }
        return squad;
    }
}
