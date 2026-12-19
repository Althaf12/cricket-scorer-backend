package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.dto.TournamentDto;
import com.eternivity.cricketscorer.exception.BadRequestException;
import com.eternivity.cricketscorer.exception.ResourceNotFoundException;
import com.eternivity.cricketscorer.model.*;
import com.eternivity.cricketscorer.repository.*;
import com.eternivity.cricketscorer.util.Constants;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

import static java.util.Objects.requireNonNullElse;

@Service
@Transactional
public class TournamentService {

    private final TournamentRepository tournaments;
    private final TournamentTeamRepository entries;
    private final TeamRepository teams;
    private final MatchRepository matches;
    private final InningsRepository innings;

    public TournamentService(TournamentRepository tournaments, TournamentTeamRepository entries, TeamRepository teams,
                             MatchRepository matches, InningsRepository innings) {
        this.tournaments = tournaments;
        this.entries = entries;
        this.teams = teams;
        this.matches = matches;
        this.innings = innings;
    }

    @Transactional(readOnly = true)
    public List<TournamentDto.Response> list(String ownerId) {
        List<Tournament> owned = tournaments.findByOwnerIdAndDeletedFalseOrderByCreatedAtDesc(ownerId);
        Map<UUID, List<TournamentTeam>> byTournament = entries
                .findByTournament_IdIn(owned.stream().map(Tournament::getId).toList())
                .stream().collect(Collectors.groupingBy(e -> e.getTournament().getId()));
        return owned.stream().map(t -> response(t, byTournament.getOrDefault(t.getId(), List.of()))).toList();
    }

    @Transactional(readOnly = true)
    public TournamentDto.Response get(String ownerId, UUID id) {
        return response(owned(ownerId, id), entries.findByTournament_IdIn(List.of(id)));
    }

    public TournamentDto.Response create(String ownerId, TournamentDto.Request request, String clientRef) {
        Tournament tournament = new Tournament();
        tournament.setOwnerId(ownerId);
        tournament.setClientRef(clientRef);
        apply(ownerId, tournament, request);
        return response(tournaments.saveAndFlush(tournament), List.of());
    }

    public TournamentDto.Response update(String ownerId, UUID id, TournamentDto.Request request) {
        Tournament tournament = owned(ownerId, id);
        apply(ownerId, tournament, request);
        tournaments.saveAndFlush(tournament);
        return get(ownerId, id);
    }

    /** Replaces the list of participating teams. */
    public TournamentDto.Response setTeams(String ownerId, UUID id, List<UUID> teamIds) {
        Tournament tournament = owned(ownerId, id);
        entries.deleteAllInBatch(entries.findByTournament_IdIn(List.of(id)));
        for (UUID teamId : new LinkedHashSet<>(teamIds)) {
            TournamentTeam entry = new TournamentTeam();
            entry.setTournament(tournament);
            entry.setTeam(teams.findByOwnerIdAndIdAndDeletedFalse(ownerId, teamId)
                    .orElseThrow(() -> new ResourceNotFoundException("Team", "id", teamId)));
            entries.save(entry);
        }
        entries.flush();
        return get(ownerId, id);
    }

    public void delete(String ownerId, UUID id) {
        owned(ownerId, id).setDeleted(true);
    }

    @Transactional(readOnly = true)
    public List<TournamentDto.Standing> standings(String ownerId, UUID id) {
        Tournament tournament = owned(ownerId, id);
        Map<UUID, Row> table = new LinkedHashMap<>();
        entries.findByTournament_IdIn(List.of(id)).forEach(e -> table.put(e.getTeam().getId(), new Row(e.getTeam().getName())));
        List<Match> counted = matches.findByOwnerIdAndTournamentIdAndDeletedFalse(ownerId, id).stream()
                .filter(m -> m.getResultType() != null)
                .filter(m -> m.getStage() == null || Constants.TABLE_STAGES.contains(m.getStage())).toList();
        Map<UUID, List<Innings>> played = counted.isEmpty() ? Map.of() : innings
                .findByMatch_IdInOrderByInningsNumberAsc(counted.stream().map(Match::getId).toList())
                .stream().collect(Collectors.groupingBy(i -> i.getMatch().getId()));
        for (Match match : counted) {
            boolean noResult = Set.of("NO_RESULT", "ABANDONED").contains(match.getResultType());
            for (UUID teamId : List.of(match.getTeamAId(), match.getTeamBId())) {
                Row row = table.get(teamId);
                if (row == null) continue;
                row.played++;
                if (noResult) row.noResult++;
                else if (match.getWinnerTeamId() == null) row.tied++;
                else if (match.getWinnerTeamId().equals(teamId)) row.won++;
                else row.lost++;
            }
            if (noResult) continue;
            for (Innings i : played.getOrDefault(match.getId(), List.of())) {
                if (i.isSuperOver()) continue;
                // A side bowled out is treated as having used its full overs.
                int balls = i.getWicketsLost() >= ScoringService.rules(match, i).maxWickets()
                        ? match.getOversPerInnings() * match.getBallsPerOver() : i.getLegalBalls();
                double overs = (double) balls / match.getBallsPerOver();
                Row batting = table.get(i.getBattingTeamId());
                Row bowling = table.get(i.getBowlingTeamId());
                if (batting != null) {
                    batting.runsFor += i.getTotalRuns();
                    batting.ballsFor += balls;
                    batting.oversFor += overs;
                }
                if (bowling != null) {
                    bowling.runsAgainst += i.getTotalRuns();
                    bowling.ballsAgainst += balls;
                    bowling.oversAgainst += overs;
                }
            }
        }
        return table.entrySet().stream().map(e -> e.getValue().standing(e.getKey(), tournament))
                .sorted(Comparator.comparingInt(TournamentDto.Standing::points).reversed()
                        .thenComparing(Comparator.comparingDouble(TournamentDto.Standing::netRunRate).reversed())
                        .thenComparing(TournamentDto.Standing::teamName)).toList();
    }

    private static final class Row {
        final String name;
        int played, won, lost, tied, noResult, runsFor, ballsFor, runsAgainst, ballsAgainst;
        double oversFor, oversAgainst;

        Row(String name) {
            this.name = name;
        }

        TournamentDto.Standing standing(UUID id, Tournament t) {
            int points = won * t.getPointsWin() + tied * t.getPointsTie()
                    + noResult * t.getPointsNoResult() + lost * t.getPointsLoss();
            double rate = (oversFor > 0 ? runsFor / oversFor : 0) - (oversAgainst > 0 ? runsAgainst / oversAgainst : 0);
            return new TournamentDto.Standing(id, name, played, won, lost, tied, noResult, points,
                    runsFor, ballsFor, runsAgainst, ballsAgainst, Math.round(rate * 1000) / 1000.0);
        }
    }

    private Tournament owned(String ownerId, UUID id) {
        return tournaments.findByOwnerIdAndIdAndDeletedFalse(ownerId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Tournament", "id", id));
    }

    private void apply(String ownerId, Tournament t, TournamentDto.Request r) {
        Constants.check(r.format(), Constants.VALID_TOURNAMENT_FORMATS, "format");
        Constants.check(r.status(), Constants.VALID_TOURNAMENT_STATUSES, "status");
        if (r.startDate() != null && r.endDate() != null && r.startDate().isAfter(r.endDate())) {
            throw new BadRequestException("The start date cannot be after the end date");
        }
        String name = r.name().trim();
        tournaments.findByOwnerIdAndNameIgnoreCaseAndDeletedFalse(ownerId, name).filter(x -> !x.getId().equals(t.getId()))
                .ifPresent(x -> { throw new BadRequestException("A tournament with this name already exists"); });
        t.setName(name);
        t.setDescription(r.description());
        t.setLogoUrl(r.logoUrl());
        t.setStartDate(r.startDate());
        t.setEndDate(r.endDate());
        t.setVenue(r.venue());
        t.setFormat(requireNonNullElse(r.format(), "LEAGUE"));
        t.setStatus(requireNonNullElse(r.status(), "PLANNED"));
        t.setPointsWin(requireNonNullElse(r.pointsWin(), 2));
        t.setPointsTie(requireNonNullElse(r.pointsTie(), 1));
        t.setPointsNoResult(requireNonNullElse(r.pointsNoResult(), 1));
        t.setPointsLoss(requireNonNullElse(r.pointsLoss(), 0));
    }

    private static TournamentDto.Response response(Tournament t, List<TournamentTeam> entered) {
        return new TournamentDto.Response(t.getId(), t.getName(), t.getDescription(), t.getLogoUrl(), t.getStartDate(),
                t.getEndDate(), t.getVenue(), t.getFormat(), t.getStatus(), t.getPointsWin(), t.getPointsTie(),
                t.getPointsNoResult(), t.getPointsLoss(),
                entered.stream().filter(e -> !e.getTeam().isDeleted()).map(e -> e.getTeam().getId()).toList(), t.getCreatedAt());
    }
}
