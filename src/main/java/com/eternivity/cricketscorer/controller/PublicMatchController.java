package com.eternivity.cricketscorer.controller;

import com.eternivity.cricketscorer.dto.MatchView;
import com.eternivity.cricketscorer.model.Match;
import com.eternivity.cricketscorer.service.LiveUpdateService;
import com.eternivity.cricketscorer.service.MatchAccessService;
import com.eternivity.cricketscorer.service.MatchViewService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Read-only live scores for anyone holding the link. */
@RestController
@RequestMapping("/api/public/matches/{token}")
public class PublicMatchController {

    private final MatchAccessService access;
    private final MatchViewService views;
    private final LiveUpdateService live;

    public PublicMatchController(MatchAccessService access, MatchViewService views, LiveUpdateService live) {
        this.access = access;
        this.views = views;
        this.live = live;
    }

    @GetMapping
    public MatchView match(@PathVariable String token) {
        return views.full(access.resolve(token));
    }

    /** Sends a "version" event now and after every change. */
    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable String token, HttpServletResponse response) {
        Match match = access.resolve(token);
        // Without this nginx holds events back until its buffer fills.
        response.setHeader("X-Accel-Buffering", "no");
        return live.subscribe(match.getId(), match.getVersion());
    }
}
