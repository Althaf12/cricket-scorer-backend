package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.dto.MatchView;
import com.eternivity.cricketscorer.dto.ScoringRequests.*;
import com.eternivity.cricketscorer.exception.BadRequestException;
import com.eternivity.cricketscorer.exception.ResourceNotFoundException;
import com.eternivity.cricketscorer.exception.VersionConflictException;
import com.eternivity.cricketscorer.model.*;
import com.eternivity.cricketscorer.repository.*;
import com.eternivity.cricketscorer.scoring.*;
import com.eternivity.cricketscorer.scoring.MatchEngine.InningsSummary;
import com.eternivity.cricketscorer.scoring.MatchEngine.Outcome;
import jakarta.persistence.EntityManager;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Everything that changes a match in play. Each call locks the match, checks the version the scorer
 * was looking at, makes one change, then replays the whole match so that totals, target and result
 * can never drift from the balls. Mirrors src/engine/operations.ts in the frontend.
 */
@Service
@Transactional
public class ScoringService {

    /** Published after every change; listeners run once the transaction has committed. */
    public record MatchChanged(UUID matchId, long version) {}

    private final MatchRepository matches;
    private final Squads squads;
    private final InningsRepository inningsRepository;
    private final DeliveryRepository deliveries;
    private final TeamRepository teams;
    private final MatchViewService views;
    private final EntityManager entityManager;
    private final ApplicationEventPublisher events;

    public ScoringService(MatchRepository matches, Squads squads, InningsRepository inningsRepository,
                          DeliveryRepository deliveries, TeamRepository teams, MatchViewService views,
                          EntityManager entityManager, ApplicationEventPublisher events) {
        this.matches = matches;
        this.squads = squads;
        this.inningsRepository = inningsRepository;
        this.deliveries = deliveries;
        this.teams = teams;
        this.views = views;
        this.entityManager = entityManager;
        this.events = events;
    }

    public MatchView startInnings(String ownerId, UUID matchId, StartInnings request) {
        Play play = load(ownerId, matchId);
        // Repeat of a call whose answer was lost on the way back.
        if (play.innings.stream().anyMatch(i -> i.entity.getId().equals(request.inningsId()))) return views.full(play.match);
        checkVersion(play, request.expectedVersion());
        requireOpen(play);
        if (play.sides.size() < 2) throw new RuleViolationException("Pick both sides before starting");
        if (play.match.getTossWinnerId() == null) throw new RuleViolationException("Record the toss before starting");
        if (inningsRepository.existsById(request.inningsId())) throw new BadRequestException("inningsId is already used");

        Outcome due = outcome(play);
        if (due.nextBattingTeamId() == null) throw new RuleViolationException("No innings is due to start");
        Innings innings = new Innings();
        innings.setId(request.inningsId());
        innings.setMatch(play.match);
        innings.setInningsNumber(play.innings.size() + 1);
        innings.setBattingTeamId(UUID.fromString(due.nextBattingTeamId()));
        innings.setBowlingTeamId(otherTeam(play.match, innings.getBattingTeamId()));
        innings.setSuperOver(due.nextIsSuperOver());
        innings.setLastManStands(play.match.isLastManStands());
        innings.setTarget(due.nextTarget());
        innings.setStatus("ONGOING");
        PlayedInnings started = new PlayedInnings(innings, new ArrayList<>());
        started.engine = engine(play, innings);
        setOnField(started, request.strikerId(), request.nonStrikerId(), request.bowlerId());
        entityManager.persist(innings);
        play.innings.add(started);
        return commit(play);
    }

    public MatchView setOnField(String ownerId, UUID matchId, OnField request) {
        Play play = load(ownerId, matchId);
        checkVersion(play, request.expectedVersion());
        requireOpen(play);
        setOnField(openInnings(play), request.strikerId(), request.nonStrikerId(), request.bowlerId());
        return commit(play);
    }

    public MatchView addBall(String ownerId, UUID matchId, BallRequest request) {
        Play play = load(ownerId, matchId);
        boolean alreadySaved = play.innings.stream().flatMap(i -> i.balls.stream())
                .anyMatch(d -> d.getEventId().equals(request.eventId()));
        if (alreadySaved) return views.full(play.match);
        checkVersion(play, request.expectedVersion());
        requireOpen(play);
        PlayedInnings innings = openInnings(play);
        if (!innings.entity.getId().equals(request.inningsId())) {
            throw new RuleViolationException("That innings is not in progress");
        }
        Delivery delivery = new Delivery();
        delivery.setEventId(request.eventId());
        delivery.setMatchId(matchId);
        delivery.setInningsId(innings.entity.getId());
        delivery.setSequenceNumber(innings.balls.size() + 1);
        copy(request, delivery);
        innings.engine.apply(ball(delivery));
        takeOnFieldFromEngine(innings);
        innings.balls.add(delivery);
        return commit(play);
    }

    public MatchView editBall(String ownerId, UUID matchId, UUID eventId, BallRequest request) {
        Play play = load(ownerId, matchId);
        checkVersion(play, request.expectedVersion());
        PlayedInnings innings = play.innings.stream()
                .filter(i -> i.balls.stream().anyMatch(d -> d.getEventId().equals(eventId))).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Delivery", "eventId", eventId));
        copy(request, innings.balls.stream().filter(d -> d.getEventId().equals(eventId)).findFirst().orElseThrow());

        recomputeKeepingPlayers(play, innings);
        return commit(play);
    }

    /** Keeps the new batter or bowler already chosen for the next ball, where that is still possible. */
    private void recomputeKeepingPlayers(Play play, PlayedInnings innings) {
        UUID striker = innings.entity.getCurrentStrikerId();
        UUID nonStriker = innings.entity.getCurrentNonStrikerId();
        UUID bowler = innings.entity.getCurrentBowlerId();
        recompute(play);
        takeOnFieldFromEngine(innings);
        refill(innings, striker, nonStriker, bowler);
    }

    public MatchView undo(String ownerId, UUID matchId, Undo request) {
        Play play = load(ownerId, matchId);
        boolean alreadyGone = request.eventId() != null && play.innings.stream().flatMap(i -> i.balls.stream())
                .noneMatch(d -> d.getEventId().equals(request.eventId()));
        if (alreadyGone) return views.full(play.match);
        checkVersion(play, request.expectedVersion());
        if (play.innings.isEmpty()) throw new RuleViolationException("There is nothing to undo");
        PlayedInnings last = play.innings.get(play.innings.size() - 1);
        if (last.balls.isEmpty()) {
            if (request.eventId() != null) throw new VersionConflictException("That is no longer the last ball");
            inningsRepository.delete(last.entity);
            inningsRepository.flush();
            play.innings.remove(last);
            return commit(play);
        }
        Delivery ball = last.balls.get(last.balls.size() - 1);
        if (!ball.getEventId().equals(request.eventId())) {
            throw new VersionConflictException("That is no longer the last ball");
        }
        last.balls.remove(ball);
        deliveries.delete(ball);
        last.endedEarly = false;
        last.entity.setCurrentStrikerId(ball.getStrikerId());
        last.entity.setCurrentNonStrikerId(ball.getNonStrikerId());
        last.entity.setCurrentBowlerId(ball.getBowlerId());
        return commit(play);
    }

    /** Closes an innings before its natural end, for example when no batters are left or rain stops play. */
    public MatchView endInnings(String ownerId, UUID matchId, Versioned request) {
        Play play = load(ownerId, matchId);
        checkVersion(play, request.expectedVersion());
        requireOpen(play);
        openInnings(play).endedEarly = true;
        return commit(play);
    }

    /**
     * Changes whether the last batter carries on alone. Only during the first innings or straight after
     * it, so that every innings is played under the same rule. Switching on reopens an innings that has
     * just ended all out; switching off ends one whose last batter has not faced a ball.
     */
    public MatchView setLastBatter(String ownerId, UUID matchId, LastBatter request) {
        Play play = load(ownerId, matchId);
        boolean playsOn = request.playsOn();
        PlayedInnings last = play.innings.isEmpty() ? null : play.innings.get(play.innings.size() - 1);
        if (playsOn == (last == null ? play.match.isLastManStands() : last.entity.isLastManStands())) {
            return views.full(play.match);
        }
        checkVersion(play, request.expectedVersion());
        requireNotCalledOff(play);
        if (play.innings.size() > 1) {
            throw new RuleViolationException("The first innings decides whether the last batter plays on");
        }
        play.match.setLastManStands(playsOn);
        if (last == null) return save(play);
        if (!playsOn && last.balls.stream().anyMatch(d -> d.getNonStrikerId() == null)) {
            throw new RuleViolationException("The last batter has already faced a ball");
        }
        last.entity.setLastManStands(playsOn);
        recomputeKeepingPlayers(play, last);
        return commit(play);
    }

    /**
     * Changes the overs of both innings, and the most one bowler may bowl. Only until the second innings
     * starts, so that both sides get the same. An innings that had used up its overs goes on when there are
     * more; one cut to what was already bowled ends.
     */
    public MatchView changeOvers(String ownerId, UUID matchId, ChangeOvers request) {
        Play play = load(ownerId, matchId);
        Match match = play.match;
        int overs = request.overs();
        Integer limit = request.maxOversPerBowler();
        if (match.getOversPerInnings() == overs && Objects.equals(match.getMaxOversPerBowler(), limit)) {
            return views.full(match);
        }
        checkVersion(play, request.expectedVersion());
        requireNotCalledOff(play);
        if (play.innings.size() > 1) {
            throw new RuleViolationException("The overs can only be changed before the second innings starts");
        }
        PlayedInnings last = play.innings.isEmpty() ? null : play.innings.get(0);
        if (last != null && last.engine.oversBegun() > overs) {
            throw new RuleViolationException("More overs than that have already been bowled");
        }
        if (limit != null) {
            if (limit * match.getPlayersPerTeam() < overs) {
                throw new RuleViolationException("The bowlers cannot cover all the overs with that limit");
            }
            if (last != null && last.engine.bowling().values().stream().anyMatch(b -> b.oversBegun() > limit)) {
                throw new RuleViolationException("A bowler has already bowled more overs than that");
            }
        }
        match.setOversPerInnings(overs);
        match.setMaxOversPerBowler(limit);
        if (last == null) return save(play);
        recompute(play);
        // Whoever was chosen for the next ball is not needed when there is none, and a bowler may have no
        // overs left under the new limit.
        UUID bowler = last.entity.getCurrentBowlerId();
        if (last.engine.isComplete()) takeOnFieldFromEngine(last);
        else if (bowler != null && !mayBowl(last.engine, bowler)) last.entity.setCurrentBowlerId(null);
        return commit(play);
    }

    /** PAUSED, ONGOING, ABANDONED, NO_RESULT, or TIE to settle for a tie instead of a super over. */
    public MatchView changeStatus(String ownerId, UUID matchId, ChangeStatus request) {
        Play play = load(ownerId, matchId);
        checkVersion(play, request.expectedVersion());
        Match match = play.match;
        boolean finished = "COMPLETED".equals(match.getStatus());
        switch (request.status()) {
            case "PAUSED" -> {
                if (!"ONGOING".equals(match.getStatus())) throw new RuleViolationException("Only a match in play can be paused");
                match.setStatus("PAUSED");
            }
            case "ONGOING" -> {
                if (finished) throw new RuleViolationException("This match is finished. Undo the last ball to reopen it");
                match.setStatus(play.innings.isEmpty() ? "PLANNED" : "ONGOING");
                clearResult(match);
            }
            case "ABANDONED", "NO_RESULT" -> {
                if (finished) throw new RuleViolationException("This match already has a result");
                match.setStatus(request.status());
                setResult(match, request.status(), null, 0);
            }
            case "TIE" -> {
                if (!outcome(play).nextIsSuperOver() || play.innings.size() % 2 != 0) {
                    throw new RuleViolationException("The scores are not level");
                }
                match.setStatus("COMPLETED");
                setResult(match, "TIE", null, 0);
            }
            default -> throw new BadRequestException("Unknown status: " + request.status());
        }
        return save(play);
    }

    // ---- loading and replaying -------------------------------------------------------------

    private static final class PlayedInnings {
        final Innings entity;
        final List<Delivery> balls;
        InningsEngine engine;
        boolean endedEarly;

        PlayedInnings(Innings entity, List<Delivery> balls) {
            this.entity = entity;
            this.balls = balls;
        }

        boolean complete() {
            return endedEarly || engine.isComplete();
        }
    }

    private static final class Play {
        Match match;
        /** Team id to everyone picked. Substitutes may field but not bat or bowl. */
        Map<UUID, List<MatchPlayer>> sides;
        List<PlayedInnings> innings;
    }

    private Play load(String ownerId, UUID matchId) {
        Play play = new Play();
        play.match = matches.findForUpdate(ownerId, matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match", "id", matchId));
        play.sides = squads.of(play.match).stream()
                .collect(Collectors.groupingBy(MatchPlayer::getTeamId));
        List<Innings> stored = inningsRepository.findByMatch_IdInOrderByInningsNumberAsc(List.of(matchId));
        Map<UUID, List<Delivery>> balls = views.deliveriesByInnings(stored);
        play.innings = new ArrayList<>();
        for (Innings entity : stored) {
            PlayedInnings innings = new PlayedInnings(entity, new ArrayList<>(balls.getOrDefault(entity.getId(), List.of())));
            innings.engine = engine(play, entity).replay(innings.balls.stream().map(ScoringService::ball).toList());
            innings.endedEarly = "COMPLETED".equals(entity.getStatus()) && !innings.engine.isComplete();
            play.innings.add(innings);
        }
        return play;
    }

    /** Replays every innings from its balls, updating all derived columns. */
    private void recompute(Play play) {
        List<InningsSummary> done = new ArrayList<>();
        for (int n = 0; n < play.innings.size(); n++) {
            PlayedInnings innings = play.innings.get(n);
            Innings entity = innings.entity;
            Outcome due = MatchEngine.evaluate(firstBattingTeam(play.match), done, play.match.isSuperOverEnabled());
            if (!entity.getBattingTeamId().toString().equals(due.nextBattingTeamId())
                    || entity.isSuperOver() != due.nextIsSuperOver()) {
                throw new RuleViolationException("That change would undo an innings that has already been played");
            }
            entity.setTarget(due.nextTarget());
            innings.engine = engine(play, entity);
            for (Delivery delivery : innings.balls) {
                InningsEngine.Applied facts = innings.engine.apply(ball(delivery));
                delivery.setOverNumber(facts.overNumber());
                delivery.setCountsAsBall(facts.countsAsBall());
                delivery.setFreeHit(facts.freeHit());
                delivery.setWicket(facts.wicket());
            }
            entity.setTotalRuns(innings.engine.runs());
            entity.setWicketsLost(innings.engine.wickets());
            entity.setLegalBalls(innings.engine.legalBalls());
            entity.setStatus(innings.complete() ? "COMPLETED" : "ONGOING");
            done.add(summary(play, innings));
        }
    }

    private Outcome outcome(Play play) {
        return MatchEngine.evaluate(firstBattingTeam(play.match),
                play.innings.stream().map(i -> summary(play, i)).toList(), play.match.isSuperOverEnabled());
    }

    private MatchView commit(Play play) {
        recompute(play);
        Match match = play.match;
        Outcome outcome = outcome(play);
        if (outcome.resultType() != null) {
            match.setStatus("COMPLETED");
            setResult(match, outcome.resultType(),
                    outcome.winnerTeamId() == null ? null : UUID.fromString(outcome.winnerTeamId()), outcome.margin());
        } else {
            match.setStatus(play.innings.isEmpty() ? "PLANNED" : "ONGOING");
            clearResult(match);
        }
        return save(play);
    }

    private MatchView save(Play play) {
        Match match = play.match;
        match.setCurrentInnings(play.innings.size());
        match.setCurrentTarget(play.innings.isEmpty() ? null
                : play.innings.get(play.innings.size() - 1).entity.getTarget());
        match.setVersion(match.getVersion() + 1);
        play.innings.forEach(i -> deliveries.saveAll(i.balls));
        matches.saveAndFlush(match);
        events.publishEvent(new MatchChanged(match.getId(), match.getVersion()));
        return views.full(match);
    }

    // ---- helpers ---------------------------------------------------------------------------

    private static void checkVersion(Play play, long expected) {
        if (play.match.getVersion() != expected) {
            throw new VersionConflictException("This match has changed on another device");
        }
    }

    private static void requireOpen(Play play) {
        if ("COMPLETED".equals(play.match.getStatus())) throw new RuleViolationException("This match is finished");
        requireNotCalledOff(play);
    }

    private static void requireNotCalledOff(Play play) {
        if (Set.of("ABANDONED", "NO_RESULT").contains(play.match.getStatus())) {
            throw new RuleViolationException("This match was called off. Resume it first");
        }
    }

    private static PlayedInnings openInnings(Play play) {
        PlayedInnings last = play.innings.isEmpty() ? null : play.innings.get(play.innings.size() - 1);
        if (last == null || last.complete()) throw new RuleViolationException("No innings is in progress");
        return last;
    }

    private static void setOnField(PlayedInnings innings, UUID striker, UUID nonStriker, UUID bowler) {
        innings.engine.checkPair(string(striker), string(nonStriker));
        if (bowler != null) innings.engine.checkBowler(bowler.toString());
        innings.entity.setCurrentStrikerId(striker);
        innings.entity.setCurrentNonStrikerId(nonStriker);
        innings.entity.setCurrentBowlerId(bowler);
    }

    private static void takeOnFieldFromEngine(PlayedInnings innings) {
        innings.entity.setCurrentStrikerId(uuid(innings.engine.strikerId()));
        innings.entity.setCurrentNonStrikerId(uuid(innings.engine.nonStrikerId()));
        innings.entity.setCurrentBowlerId(uuid(innings.engine.bowlerId()));
    }

    private static void refill(PlayedInnings innings, UUID oldStriker, UUID oldNonStriker, UUID oldBowler) {
        if (innings.complete()) return;
        Innings entity = innings.entity;
        for (UUID id : Arrays.asList(oldStriker, oldNonStriker)) {
            if (id == null || id.equals(entity.getCurrentStrikerId()) || id.equals(entity.getCurrentNonStrikerId())
                    || innings.engine.dismissed().contains(id.toString())) continue;
            if (entity.getCurrentStrikerId() == null) entity.setCurrentStrikerId(id);
            else if (entity.getCurrentNonStrikerId() == null) entity.setCurrentNonStrikerId(id);
        }
        // Otherwise the scorer will be asked to choose again.
        if (entity.getCurrentBowlerId() == null && oldBowler != null && mayBowl(innings.engine, oldBowler)) {
            entity.setCurrentBowlerId(oldBowler);
        }
    }

    private static boolean mayBowl(InningsEngine engine, UUID bowler) {
        try {
            engine.checkBowler(bowler.toString());
            return true;
        } catch (RuleViolationException notAllowed) {
            return false;
        }
    }

    static Rules rules(Match match, Innings innings) {
        int maxWickets = match.getPlayersPerTeam() - (innings.isLastManStands() ? 0 : 1);
        Rules rules = new Rules(match.getOversPerInnings(), match.getBallsPerOver(), maxWickets, match.getMaxOversPerBowler(),
                match.isFreeHitEnabled(), match.getWideRuns(), match.getNoBallRuns(), innings.isLastManStands());
        return innings.isSuperOver() ? rules.forSuperOver() : rules;
    }

    /** Replays one stored innings without changing anything, for statistics. */
    static InningsEngine replay(Match match, Innings innings, List<MatchPlayer> squads, List<Delivery> balls) {
        Play play = new Play();
        play.match = match;
        play.sides = squads.stream().collect(Collectors.groupingBy(MatchPlayer::getTeamId));
        return engine(play, innings).replay(balls.stream().map(ScoringService::ball).toList());
    }

    private static InningsEngine engine(Play play, Innings innings) {
        return new InningsEngine(rules(play.match, innings),
                side(play, innings.getBattingTeamId()), side(play, innings.getBowlingTeamId()),
                allOf(play, innings.getBowlingTeamId()), innings.getTarget());
    }

    private static List<String> side(Play play, UUID teamId) {
        return play.sides.get(teamId).stream().filter(p -> !p.isSubstitute()).map(p -> p.getPlayerId().toString()).toList();
    }

    private static List<String> allOf(Play play, UUID teamId) {
        return play.sides.get(teamId).stream().map(p -> p.getPlayerId().toString()).toList();
    }

    private static InningsSummary summary(Play play, PlayedInnings innings) {
        return new InningsSummary(innings.entity.getBattingTeamId().toString(), innings.entity.getBowlingTeamId().toString(),
                innings.engine.runs(), innings.engine.wickets(),
                rules(play.match, innings.entity).maxWickets(), innings.complete());
    }

    private static String firstBattingTeam(Match match) {
        UUID winner = match.getTossWinnerId();
        return ("BAT".equals(match.getTossDecision()) ? winner : otherTeam(match, winner)).toString();
    }

    private static UUID otherTeam(Match match, UUID team) {
        return match.getTeamAId().equals(team) ? match.getTeamBId() : match.getTeamAId();
    }

    private void setResult(Match match, String type, UUID winner, int margin) {
        match.setResultType(type);
        match.setWinnerTeamId(winner);
        String name = winner == null ? null : teams.findById(winner).map(Team::getName).orElse("Winner");
        match.setMatchResult(MatchEngine.describe(type, name, margin));
    }

    private static void clearResult(Match match) {
        match.setResultType(null);
        match.setWinnerTeamId(null);
        match.setMatchResult(null);
    }

    private static void copy(BallRequest from, Delivery to) {
        to.setStrikerId(from.strikerId());
        to.setNonStrikerId(from.nonStrikerId());
        to.setBowlerId(from.bowlerId());
        to.setBatterRuns(from.batterRuns());
        to.setBoundary(from.boundary());
        to.setExtraType(from.extraType());
        to.setExtraRuns(from.extraRuns());
        to.setSecondaryExtraType(from.secondaryExtraType());
        to.setPenaltyRuns(from.penaltyRuns());
        to.setDismissalType(from.dismissalType());
        to.setDismissedPlayerId(from.dismissedPlayerId());
        to.setFielderId(from.fielderId());
        to.setCommentary(from.commentary());
    }

    static Ball ball(Delivery d) {
        return new Ball(d.getStrikerId().toString(), string(d.getNonStrikerId()), d.getBowlerId().toString(),
                d.getBatterRuns(), d.isBoundary(), d.getExtraType(), d.getExtraRuns(), d.getSecondaryExtraType(),
                d.getPenaltyRuns(), d.getDismissalType(), string(d.getDismissedPlayerId()), string(d.getFielderId()));
    }

    private static String string(UUID id) {
        return id == null ? null : id.toString();
    }

    private static UUID uuid(String id) {
        return id == null ? null : UUID.fromString(id);
    }
}
