package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.dto.PlayerStats;
import com.eternivity.cricketscorer.model.*;
import com.eternivity.cricketscorer.repository.*;
import com.eternivity.cricketscorer.scoring.BattingCard;
import com.eternivity.cricketscorer.scoring.BowlingCard;
import com.eternivity.cricketscorer.scoring.InningsEngine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Builds career figures by replaying every innings the player was part of. */
@Service
@Transactional(readOnly = true)
public class PlayerStatsService {

    private static final int RECENT = 10;

    private final PlayerService players;
    private final MatchPlayerRepository squads;
    private final MatchRepository matches;
    private final InningsRepository innings;
    private final TeamRepository teams;
    private final MatchViewService views;

    public PlayerStatsService(PlayerService players, MatchPlayerRepository squads, MatchRepository matches,
                              InningsRepository innings, TeamRepository teams, MatchViewService views) {
        this.players = players;
        this.squads = squads;
        this.matches = matches;
        this.innings = innings;
        this.teams = teams;
        this.views = views;
    }

    public PlayerStats stats(String ownerId, UUID playerId) {
        players.owned(ownerId, playerId);
        String id = playerId.toString();
        Map<UUID, MatchPlayer> picked = squads.findByPlayerId(playerId).stream()
                .filter(p -> !p.isSubstitute()).collect(Collectors.toMap(MatchPlayer::getMatchId, Function.identity()));
        List<Match> played = matches.findAllById(picked.keySet()).stream()
                .filter(m -> !m.isDeleted() && m.getCurrentInnings() > 0)
                .sorted(Comparator.comparing(Match::getCreatedAt).reversed()).toList();
        Map<UUID, List<Innings>> byMatch = played.isEmpty() ? Map.of() : innings
                .findByMatch_IdInOrderByInningsNumberAsc(played.stream().map(Match::getId).toList()).stream()
                .filter(i -> !i.isSuperOver()).collect(Collectors.groupingBy(i -> i.getMatch().getId()));
        Map<UUID, List<Delivery>> balls = views.deliveriesByInnings(byMatch.values().stream().flatMap(List::stream).toList());

        Totals t = new Totals();
        List<PlayerStats.Appearance> recent = new ArrayList<>();
        for (Match match : played) {
            BattingCard bat = null;
            BowlingCard bowl = null;
            for (Innings i : byMatch.getOrDefault(match.getId(), List.of())) {
                InningsEngine engine = ScoringService.replay(match, i,
                        squads.findByMatchIdOrderByBattingOrderAsc(match.getId()), balls.getOrDefault(i.getId(), List.of()));
                if (engine.batting().containsKey(id)) t.add(bat = engine.batting().get(id));
                if (engine.bowling().containsKey(id)) t.add(bowl = engine.bowling().get(id));
                engine.batting().values().forEach(card -> t.addFielding(card, id));
            }
            if (recent.size() < RECENT) {
                UUID own = picked.get(match.getId()).getTeamId();
                UUID opponent = match.getTeamAId().equals(own) ? match.getTeamBId() : match.getTeamAId();
                recent.add(new PlayerStats.Appearance(match.getId(), match.getMatchDate(),
                        teams.findById(opponent).map(Team::getName).orElse(""),
                        bat == null ? null : bat.runs, bat == null ? null : bat.balls, bat != null && bat.out,
                        bowl == null ? null : bowl.wickets, bowl == null ? null : bowl.runs));
            }
        }
        return t.build(played.size(), recent);
    }

    private static final class Totals {
        int batInnings, notOuts, runs, balls, fours, sixes, fifties, hundreds, high;
        boolean highNotOut;
        int bowlInnings, legalBalls, conceded, wickets, maidens, bestWickets, bestRuns;
        int catches, stumpings, runOuts;

        void add(BattingCard c) {
            batInnings++;
            if (!c.out) notOuts++;
            runs += c.runs;
            balls += c.balls;
            fours += c.fours;
            sixes += c.sixes;
            if (c.runs >= 100) hundreds++;
            else if (c.runs >= 50) fifties++;
            if (c.runs > high || (c.runs == high && !c.out)) {
                high = c.runs;
                highNotOut = !c.out;
            }
        }

        void add(BowlingCard c) {
            if (bowlInnings == 0 || c.wickets > bestWickets || (c.wickets == bestWickets && c.runs < bestRuns)) {
                bestWickets = c.wickets;
                bestRuns = c.runs;
            }
            bowlInnings++;
            legalBalls += c.legalBalls;
            conceded += c.runs;
            wickets += c.wickets;
            maidens += c.maidens;
        }

        void addFielding(BattingCard c, String id) {
            if (c.dismissalType == null) return;
            switch (c.dismissalType) {
                case "CAUGHT" -> { if (id.equals(c.fielderId)) catches++; }
                case "CAUGHT_AND_BOWLED" -> { if (id.equals(c.bowlerId)) catches++; }
                case "STUMPED" -> { if (id.equals(c.fielderId)) stumpings++; }
                case "RUN_OUT" -> { if (id.equals(c.fielderId)) runOuts++; }
                default -> { }
            }
        }

        PlayerStats build(int matches, List<PlayerStats.Appearance> recent) {
            return new PlayerStats(matches,
                    new PlayerStats.Batting(batInnings, notOuts, runs, balls, fours, sixes, fifties, hundreds, high, highNotOut,
                            ratio(runs, batInnings - notOuts, 1), ratio(runs, balls, 100)),
                    new PlayerStats.Bowling(bowlInnings, legalBalls, conceded, wickets, maidens, bestWickets, bestRuns,
                            ratio(conceded, wickets, 1), ratio(conceded, legalBalls, 6), ratio(legalBalls, wickets, 1)),
                    new PlayerStats.Fielding(catches, stumpings, runOuts), recent);
        }

        private static Double ratio(int top, int bottom, int scale) {
            return bottom == 0 ? null : Math.round((double) top * scale / bottom * 100) / 100.0;
        }
    }
}
