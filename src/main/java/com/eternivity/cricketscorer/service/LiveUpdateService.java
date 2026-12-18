package com.eternivity.cricketscorer.service;

import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class LiveUpdateService {

    private final ConcurrentHashMap<UUID, CopyOnWriteArrayList<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter subscribe(UUID matchId) {
        SseEmitter emitter = new SseEmitter(30 * 60 * 1000L);
        CopyOnWriteArrayList<SseEmitter> matchEmitters =
                emitters.computeIfAbsent(matchId, ignored -> new CopyOnWriteArrayList<>());
        matchEmitters.add(emitter);
        emitter.onCompletion(() -> remove(matchId, emitter));
        emitter.onTimeout(() -> remove(matchId, emitter));
        emitter.onError(ignored -> remove(matchId, emitter));
        return emitter;
    }

    public void broadcast(UUID matchId, Object snapshot) {
        CopyOnWriteArrayList<SseEmitter> matchEmitters = emitters.get(matchId);
        if (matchEmitters == null) return;
        for (SseEmitter emitter : List.copyOf(matchEmitters)) {
            try {
                emitter.send(SseEmitter.event().name("score").id(String.valueOf(System.currentTimeMillis())).data(snapshot));
            } catch (Exception ex) {
                emitter.completeWithError(ex);
                remove(matchId, emitter);
            }
        }
    }

    @Scheduled(fixedRate = 25000)
    public void heartbeat() {
        for (CopyOnWriteArrayList<SseEmitter> matchEmitters : emitters.values()) {
            for (SseEmitter emitter : List.copyOf(matchEmitters)) {
                try {
                    emitter.send(SseEmitter.event().comment("keep-alive"));
                } catch (Exception ex) {
                    emitter.completeWithError(ex);
                }
            }
        }
    }

    private void remove(UUID matchId, SseEmitter emitter) {
        CopyOnWriteArrayList<SseEmitter> matchEmitters = emitters.get(matchId);
        if (matchEmitters == null) return;
        matchEmitters.remove(emitter);
        if (matchEmitters.isEmpty()) emitters.remove(matchId);
    }
}
