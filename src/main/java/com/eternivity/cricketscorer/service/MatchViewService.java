package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.dto.MatchView;
import com.eternivity.cricketscorer.model.*;
import com.eternivity.cricketscorer.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Assembles MatchView from the stored match. */
@Service
@Transactional(readOnly = true)
public class MatchViewService {

    private final TeamRepository teams;
    private final PlayerRepository playerRecords;
    private final MatchPlayerRepository squads;
    private final InningsRepository innings;
    private final DeliveryRepository deliveries;

    public MatchViewService(TeamRepository teams, PlayerRepository playerRecords, MatchPlayerRepository squads,
                            InningsRepository innings, DeliveryRepository deliveries) {
        this.teams = teams;
        this.playerRecords = playerRecords;
        this.squads = squads;
        this.innings = innings;
        this.deliveries = deliveries;
    }

    /** The complete match, with squads and every ball. */
    public MatchView full(Match match) {
        List<Innings> played = innings.findByMatch_IdInOrderByInningsNumberAsc(List.of(match.getId()));
        Map<UUID, List<Delivery>> balls = deliveriesByInnings(played);
        List<MatchPlayer> squad = squads.findByMatchIdOrderByBattingOrderAsc(match.getId());
        Map<UUID, String> current = currentNames(squad);
        Map<UUID, List<MatchView.SquadPlayer>> players = squad.stream().collect(Collectors.groupingBy(MatchPlayer::getTeamId,
                Collectors.mapping(p -> squadPlayer(p, current), Collectors.toList())));
        Map<UUID, Team> names = teamsById(List.of(match));
        return new MatchView(info(match), sides(match, names, players),
                played.stream().map(i -> inningsView(i, balls.getOrDefault(i.getId(), List.of()))).toList());
    }

    /** Scores only, for lists. */
    public List<MatchView> summaries(List<Match> matches) {
        if (matches.isEmpty()) return List.of();
        Map<UUID, Team> names = teamsById(matches);
        Map<UUID, List<Innings>> played = innings
                .findByMatch_IdInOrderByInningsNumberAsc(matches.stream().map(Match::getId).toList())
                .stream().collect(Collectors.groupingBy(i -> i.getMatch().getId()));
        return matches.stream().map(m -> new MatchView(info(m), sides(m, names, Map.of()),
                played.getOrDefault(m.getId(), List.of()).stream().map(i -> inningsView(i, List.of())).toList())).toList();
    }

    Map<UUID, List<Delivery>> deliveriesByInnings(List<Innings> played) {
        if (played.isEmpty()) return Map.of();
        return deliveries.findByInningsIdInOrderBySequenceNumberAsc(played.stream().map(Innings::getId).toList())
                .stream().collect(Collectors.groupingBy(Delivery::getInningsId));
    }

    private Map<UUID, Team> teamsById(List<Match> matches) {
        Set<UUID> ids = matches.stream().flatMap(m -> Stream.of(m.getTeamAId(), m.getTeamBId())).collect(Collectors.toSet());
        // Includes deleted teams: their old matches keep their names.
        return teams.findAllById(ids).stream().collect(Collectors.toMap(Team::getId, Function.identity()));
    }

    private static List<MatchView.TeamView> sides(Match m, Map<UUID, Team> teams,
                                                  Map<UUID, List<MatchView.SquadPlayer>> players) {
        return Stream.of(m.getTeamAId(), m.getTeamBId()).map(id -> {
            Team t = teams.get(id);
            return new MatchView.TeamView(id, t.getName(), t.getShortName(), t.getLogoUrl(),
                    players.getOrDefault(id, List.of()));
        }).toList();
    }

    /**
     * Each player's name as it is now, so a rename shows in every match. Includes deleted players:
     * their old matches keep their last name. The name stored with the squad is only a fallback.
     */
    private Map<UUID, String> currentNames(List<MatchPlayer> squad) {
        Set<UUID> ids = squad.stream().map(MatchPlayer::getPlayerId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) return Map.of();
        return playerRecords.findAllById(ids).stream().collect(Collectors.toMap(Player::getId, MatchViewService::shownName));
    }

    /** The display name when there is one, otherwise the full name: the same rule as when the squad is picked. */
    static String shownName(Player p) {
        return p.getDisplayName() == null || p.getDisplayName().isBlank() ? p.getFullName() : p.getDisplayName();
    }

    private static MatchView.SquadPlayer squadPlayer(MatchPlayer p, Map<UUID, String> current) {
        return new MatchView.SquadPlayer(p.getPlayerId(), current.getOrDefault(p.getPlayerId(), p.getPlayerName()), p.getBattingOrder(),
                p.isCaptain(), p.isKeeper(), p.isSubstitute());
    }

    private static MatchView.MatchInfo info(Match m) {
        return new MatchView.MatchInfo(m.getId(), m.getTitle(), m.getTournamentId(), m.getStage(), m.getMatchNumber(),
                m.getMatchFormat(), m.getOversPerInnings(), m.getPlayersPerTeam(), m.getMaxOversPerBowler(), m.getBallsPerOver(),
                m.isFreeHitEnabled(), m.isSuperOverEnabled(), m.isLastManStands(), m.getWideRuns(), m.getNoBallRuns(),
                m.getBallType(), m.getVenue(), m.getMatchDate(), m.getTossWinnerId(), m.getTossDecision(),
                m.getStatus(), m.getResultType(), m.getWinnerTeamId(), m.getMatchResult(), m.getVersion(),
                m.getCreatedAt(), m.getUpdatedAt());
    }

    private static MatchView.InningsView inningsView(Innings i, List<Delivery> balls) {
        return new MatchView.InningsView(i.getId(), i.getInningsNumber(), i.getBattingTeamId(), i.getBowlingTeamId(),
                i.getStatus(), i.isSuperOver(), i.isLastManStands(), i.getTarget(), i.getTotalRuns(), i.getWicketsLost(), i.getLegalBalls(),
                i.getCurrentStrikerId(), i.getCurrentNonStrikerId(), i.getCurrentBowlerId(),
                balls.stream().map(MatchViewService::deliveryView).toList());
    }

    private static MatchView.DeliveryView deliveryView(Delivery d) {
        return new MatchView.DeliveryView(d.getEventId(), d.getSequenceNumber(), d.getOverNumber(),
                d.getStrikerId(), d.getNonStrikerId(), d.getBowlerId(), d.getBatterRuns(), d.isBoundary(),
                d.getExtraType(), d.getExtraRuns(), d.getSecondaryExtraType(), d.getPenaltyRuns(),
                d.isFreeHit(), d.isCountsAsBall(), d.isWicket(), d.getDismissalType(), d.getDismissedPlayerId(),
                d.getFielderId(), d.getCommentary(), d.getTimestamp());
    }
}
