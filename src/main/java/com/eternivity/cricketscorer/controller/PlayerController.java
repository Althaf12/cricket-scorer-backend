package com.eternivity.cricketscorer.controller;

import com.eternivity.cricketscorer.dto.*;
import com.eternivity.cricketscorer.security.CurrentUser;
import com.eternivity.cricketscorer.service.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/players")
public class PlayerController {

    private final PlayerService service;
    private final PlayerStatsService statsService;

    public PlayerController(PlayerService service, PlayerStatsService statsService) {
        this.service = service;
        this.statsService = statsService;
    }

    @GetMapping
    public List<PlayerDto.Response> list(@CurrentUser String userId) {
        return service.list(userId);
    }

    @GetMapping("/{id}")
    public PlayerDto.Response get(@CurrentUser String userId, @PathVariable UUID id) {
        return service.get(userId, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlayerDto.Response create(@CurrentUser String userId, @Valid @RequestBody PlayerDto.Request request) {
        return service.create(userId, request, null);
    }

    @PutMapping("/{id}")
    public PlayerDto.Response update(@CurrentUser String userId, @PathVariable UUID id, @Valid @RequestBody PlayerDto.Request request) {
        return service.update(userId, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentUser String userId, @PathVariable UUID id) {
        service.delete(userId, id);
    }

    @GetMapping("/{id}/stats")
    public PlayerStats stats(@CurrentUser String userId, @PathVariable UUID id) {
        return statsService.stats(userId, id);
    }
}
