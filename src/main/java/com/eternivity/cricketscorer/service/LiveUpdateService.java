package com.eternivity.cricketscorer.service;

import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Tells open live pages that a match has a new version. They then fetch the match themselves. */
@Service
public class LiveUpdateService {

    private static final long TIMEOUT_MS = 30 * 60 * 1000L;
    private static final int MAX_VIEWERS_PER_MATCH = 1000;

    private final Map<UUID, Set<SseEmitter>> viewers = new ConcurrentHashMap<>();

    public SseEmitter subscribe(UUID matchId, long version) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        viewers.compute(matchId, (id, set) -> {
            Set<SseEmitter> watching = set == null ? ConcurrentHashMap.newKeySet() : set;
            if (watching.size() >= MAX_VIEWERS_PER_MATCH) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
            }
            watching.add(emitter);
            return watching;
        });
        emitter.onCompletion(() -> remove(matchId, emitter));
        emitter.onTimeout(emitter::complete);
        emitter.onError(ignored -> remove(matchId, emitter));
        send(matchId, emitter, versionEvent(version));
        return emitter;
    }

    @TransactionalEventListener
    public void onMatchChanged(ScoringService.MatchChanged event) {
        for (SseEmitter emitter : viewers.getOrDefault(event.matchId(), Set.of())) {
            send(event.matchId(), emitter, versionEvent(event.version()));
        }
    }

    /** Stops proxies closing quiet connections, and notices viewers who have left. */
    @Scheduled(fixedRate = 25_000)
    void heartbeat() {
        viewers.forEach((matchId, set) ->
                set.forEach(emitter -> send(matchId, emitter, SseEmitter.event().comment("keep-alive"))));
    }

    private static SseEmitter.SseEventBuilder versionEvent(long version) {
        return SseEmitter.event().name("version").data(version);
    }

    private void send(UUID matchId, SseEmitter emitter, SseEmitter.SseEventBuilder event) {
        try {
            emitter.send(event);
        } catch (IOException | IllegalStateException gone) {
            remove(matchId, emitter);
        }
    }

    private void remove(UUID matchId, SseEmitter emitter) {
        viewers.computeIfPresent(matchId, (id, set) -> {
            set.remove(emitter);
            return set.isEmpty() ? null : set;
        });
    }
}
