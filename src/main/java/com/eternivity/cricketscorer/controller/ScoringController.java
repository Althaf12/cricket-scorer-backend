package com.eternivity.cricketscorer.controller;

import com.eternivity.cricketscorer.dto.MatchView;
import com.eternivity.cricketscorer.dto.ScoringRequests.*;
import com.eternivity.cricketscorer.security.CurrentUser;
import com.eternivity.cricketscorer.service.ScorerLeaseService;
import com.eternivity.cricketscorer.service.ScoringService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Scoring calls. All but the lease itself need X-Scorer-Session, and all return the updated match. */
@RestController
@RequestMapping("/api/v1/matches/{matchId}")
public class ScoringController {

    private static final String SESSION = "X-Scorer-Session";

    private final ScoringService scoring;
    private final ScorerLeaseService leases;

    public ScoringController(ScoringService scoring, ScorerLeaseService leases) {
        this.scoring = scoring;
        this.leases = leases;
    }

    @PostMapping("/lease")
    public ScorerLeaseService.Lease acquire(@CurrentUser String userId, @PathVariable UUID matchId,
                                            @RequestParam(defaultValue = "false") boolean takeOver) {
        return leases.acquire(userId, matchId, takeOver);
    }

    @PutMapping("/lease")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void renew(@CurrentUser String userId, @PathVariable UUID matchId, @RequestHeader(SESSION) String session) {
        leases.renew(userId, matchId, session);
    }

    @PostMapping("/innings")
    public MatchView startInnings(@CurrentUser String userId, @PathVariable UUID matchId,
                                  @RequestHeader(SESSION) String session, @Valid @RequestBody StartInnings request) {
        leases.renew(userId, matchId, session);
        return scoring.startInnings(userId, matchId, request);
    }

    @PostMapping("/innings/end")
    public MatchView endInnings(@CurrentUser String userId, @PathVariable UUID matchId,
                                @RequestHeader(SESSION) String session, @Valid @RequestBody Versioned request) {
        leases.renew(userId, matchId, session);
        return scoring.endInnings(userId, matchId, request);
    }

    /** Sets who is batting and bowling for the next ball. */
    @PutMapping("/on-field")
    public MatchView onField(@CurrentUser String userId, @PathVariable UUID matchId,
                             @RequestHeader(SESSION) String session, @Valid @RequestBody OnField request) {
        leases.renew(userId, matchId, session);
        return scoring.setOnField(userId, matchId, request);
    }

    @PostMapping("/deliveries")
    public MatchView addBall(@CurrentUser String userId, @PathVariable UUID matchId,
                             @RequestHeader(SESSION) String session, @Valid @RequestBody BallRequest request) {
        leases.renew(userId, matchId, session);
        return scoring.addBall(userId, matchId, request);
    }

    @PutMapping("/deliveries/{eventId}")
    public MatchView editBall(@CurrentUser String userId, @PathVariable UUID matchId, @PathVariable UUID eventId,
                              @RequestHeader(SESSION) String session, @Valid @RequestBody BallRequest request) {
        leases.renew(userId, matchId, session);
        return scoring.editBall(userId, matchId, eventId, request);
    }

    /** Lets the last batter carry on alone after all, or ends the innings before they face a ball. */
    @PutMapping("/last-batter")
    public MatchView lastBatter(@CurrentUser String userId, @PathVariable UUID matchId,
                                @RequestHeader(SESSION) String session, @Valid @RequestBody LastBatter request) {
        leases.renew(userId, matchId, session);
        return scoring.setLastBatter(userId, matchId, request);
    }

    /** Makes the match longer or shorter, until the second innings starts. */
    @PutMapping("/overs")
    public MatchView overs(@CurrentUser String userId, @PathVariable UUID matchId,
                           @RequestHeader(SESSION) String session, @Valid @RequestBody ChangeOvers request) {
        leases.renew(userId, matchId, session);
        return scoring.changeOvers(userId, matchId, request);
    }

    @PostMapping("/undo")
    public MatchView undo(@CurrentUser String userId, @PathVariable UUID matchId,
                          @RequestHeader(SESSION) String session, @Valid @RequestBody Undo request) {
        leases.renew(userId, matchId, session);
        return scoring.undo(userId, matchId, request);
    }

    @PutMapping("/status")
    public MatchView status(@CurrentUser String userId, @PathVariable UUID matchId,
                            @RequestHeader(SESSION) String session, @Valid @RequestBody ChangeStatus request) {
        leases.renew(userId, matchId, session);
        return scoring.changeStatus(userId, matchId, request);
    }
}
