package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.dto.*;
import com.eternivity.cricketscorer.dto.ImportDto.*;
import com.eternivity.cricketscorer.dto.ScoringRequests.*;
import com.eternivity.cricketscorer.exception.BadRequestException;
import com.eternivity.cricketscorer.exception.ResourceNotFoundException;
import com.eternivity.cricketscorer.exception.ValidationException;
import com.eternivity.cricketscorer.scoring.RuleViolationException;
import com.eternivity.cricketscorer.model.*;
import com.eternivity.cricketscorer.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;
import java.util.function.Supplier;

/** Copies guest data into an account. Each item succeeds or fails on its own. */
@Service
public class ImportService {

    private static final Logger log = LoggerFactory.getLogger(ImportService.class);

    private final PlayerService players;
    private final TeamService teams;
    private final TournamentService tournaments;
    private final MatchService matches;
    private final ScoringService scoring;
    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;
    private final TournamentRepository tournamentRepository;
    private final MatchRepository matchRepository;
    private final TransactionTemplate transaction;

    public ImportService(PlayerService players, TeamService teams, TournamentService tournaments, MatchService matches,
                         ScoringService scoring, PlayerRepository playerRepository, TeamRepository teamRepository,
                         TournamentRepository tournamentRepository, MatchRepository matchRepository,
                         PlatformTransactionManager transactionManager) {
        this.players = players;
        this.teams = teams;
        this.tournaments = tournaments;
        this.matches = matches;
        this.scoring = scoring;
        this.playerRepository = playerRepository;
        this.teamRepository = teamRepository;
        this.tournamentRepository = tournamentRepository;
        this.matchRepository = matchRepository;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public List<Result> run(String ownerId, Request request) {
        Session s = new Session();
        for (PlayerItem p : request.players()) {
            s.item("PLAYER", p.id(),
                    () -> playerRepository.findByOwnerIdAndClientRef(ownerId, p.id().toString()).filter(x -> !x.isDeleted())
                            .or(() -> playerRepository.findByOwnerIdAndFullNameIgnoreCaseAndDeletedFalse(ownerId, p.data().fullName().trim()))
                            .map(Player::getId),
                    () -> players.create(ownerId, p.data(), freeRef(playerRepository.findByOwnerIdAndClientRef(ownerId, p.id().toString()), p.id())).id());
        }
        for (TeamItem t : request.teams()) {
            s.item("TEAM", t.id(),
                    () -> teamRepository.findByOwnerIdAndClientRef(ownerId, t.id().toString()).filter(x -> !x.isDeleted())
                            .or(() -> teamRepository.findByOwnerIdAndNameIgnoreCaseAndDeletedFalse(ownerId, t.data().name().trim()))
                            .map(Team::getId),
                    () -> {
                        UUID id = teams.create(ownerId, t.data(), freeRef(teamRepository.findByOwnerIdAndClientRef(ownerId, t.id().toString()), t.id())).id();
                        teams.setPlayers(ownerId, id, t.players().stream().map(m ->
                                new TeamDto.Member(s.map(m.playerId()), m.captain(), m.viceCaptain(), m.keeper())).toList());
                        return id;
                    });
        }
        for (TournamentItem t : request.tournaments()) {
            s.item("TOURNAMENT", t.id(),
                    () -> tournamentRepository.findByOwnerIdAndClientRef(ownerId, t.id().toString()).filter(x -> !x.isDeleted())
                            .or(() -> tournamentRepository.findByOwnerIdAndNameIgnoreCaseAndDeletedFalse(ownerId, t.data().name().trim()))
                            .map(Tournament::getId),
                    () -> {
                        UUID id = tournaments.create(ownerId, t.data(), freeRef(tournamentRepository.findByOwnerIdAndClientRef(ownerId, t.id().toString()), t.id())).id();
                        tournaments.setTeams(ownerId, id, t.teamIds().stream().map(s::map).toList());
                        return id;
                    });
        }
        for (MatchItem m : request.matches()) {
            s.item("MATCH", m.id(),
                    () -> matchRepository.findByOwnerIdAndClientRef(ownerId, m.id().toString()).filter(x -> !x.isDeleted()).map(Match::getId),
                    () -> replay(ownerId, s, m, freeRef(matchRepository.findByOwnerIdAndClientRef(ownerId, m.id().toString()), m.id())));
        }
        return s.results;
    }

    /** A deleted earlier import still holds the reference, so the new copy goes without one. */
    private static String freeRef(Optional<?> taken, UUID id) {
        return taken.isPresent() ? null : id.toString();
    }

    /** Plays the match again through the normal scoring service, so imported scores obey the same rules. */
    private UUID replay(String ownerId, Session s, MatchItem item, String clientRef) {
        MatchView view = matches.create(ownerId, s.remap(item.data()), clientRef);
        UUID matchId = view.match().id();
        if (view.match().quick()) {
            s.standIns(matchId, view.teams().get(0).id(), item.teamAStandIns());
            s.standIns(matchId, view.teams().get(1).id(), item.teamBStandIns());
        }
        for (InningsItem i : item.innings()) {
            UUID inningsId = UUID.randomUUID();
            view = scoring.startInnings(ownerId, matchId, new StartInnings(view.match().version(), inningsId,
                    s.map(i.strikerId()), s.map(i.nonStrikerId()), s.map(i.bowlerId())));
            if (i.lastManStands() != null) {
                view = scoring.setLastBatter(ownerId, matchId, new LastBatter(view.match().version(), i.lastManStands()));
            }
            for (BallRequest b : i.balls()) {
                view = scoring.addBall(ownerId, matchId, new BallRequest(view.match().version(), UUID.randomUUID(), inningsId,
                        s.map(b.strikerId()), s.map(b.nonStrikerId()), s.map(b.bowlerId()), b.batterRuns(), b.boundary(),
                        b.extraType(), b.extraRuns(), b.secondaryExtraType(), b.penaltyRuns(), b.dismissalType(),
                        s.map(b.dismissedPlayerId()), s.map(b.fielderId()), b.commentary()));
            }
            if (i.endedEarly()) view = scoring.endInnings(ownerId, matchId, new Versioned(view.match().version()));
        }
        if (item.finalStatus() != null) {
            scoring.changeStatus(ownerId, matchId, new ChangeStatus(view.match().version(), item.finalStatus()));
        }
        return matchId;
    }

    private final class Session {
        final Map<UUID, UUID> serverIds = new HashMap<>();
        final List<Result> results = new ArrayList<>();

        void item(String type, UUID id, Supplier<Optional<UUID>> existing, Supplier<UUID> create) {
            try {
                Optional<UUID> found = existing.get();
                UUID serverId = found.orElseGet(() -> transaction.execute(status -> create.get()));
                serverIds.put(id, serverId);
                results.add(new Result(type, id, serverId, found.isPresent() ? "EXISTING" : "CREATED", null));
            } catch (RuntimeException ex) {
                boolean expected = ex instanceof RuleViolationException || ex instanceof BadRequestException
                        || ex instanceof ResourceNotFoundException || ex instanceof ValidationException;
                if (!expected) log.warn("Import of {} {} failed", type, id, ex);
                results.add(new Result(type, id, null, "FAILED", expected ? ex.getMessage() : "This could not be saved"));
            }
        }

        /** A quick match's stand-ins on the device become the server's, side by side in batting order. */
        void standIns(UUID matchId, UUID teamId, List<UUID> deviceIds) {
            if (deviceIds == null) return;
            for (int n = 1; n <= deviceIds.size(); n++) serverIds.put(deviceIds.get(n - 1), Squads.standIn(matchId, teamId, n));
        }

        UUID map(UUID deviceId) {
            if (deviceId == null) return null;
            UUID serverId = serverIds.get(deviceId);
            if (serverId == null) throw new ResourceNotFoundException("Something this depends on was not imported");
            return serverId;
        }

        MatchRequest remap(MatchRequest r) {
            return new MatchRequest(r.title(), map(r.teamAId()), map(r.teamBId()), map(r.tournamentId()), r.stage(),
                    r.matchNumber(), r.matchFormat(), r.oversPerInnings(), r.playersPerTeam(), r.maxOversPerBowler(),
                    r.ballsPerOver(), r.freeHitEnabled(), r.superOverEnabled(), r.lastManStands(), r.wideRuns(), r.noBallRuns(), r.ballType(),
                    r.venue(), r.matchDate(), map(r.tossWinnerId()), r.tossDecision(), remap(r.teamASquad()), remap(r.teamBSquad()), r.quick());
        }

        private List<MatchRequest.SquadEntry> remap(List<MatchRequest.SquadEntry> squad) {
            return squad == null ? null : squad.stream().map(e ->
                    new MatchRequest.SquadEntry(map(e.playerId()), e.captain(), e.keeper(), e.substitute())).toList();
        }
    }
}
