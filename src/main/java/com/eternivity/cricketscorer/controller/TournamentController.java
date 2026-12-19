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
@RequestMapping("/api/v1/tournaments")
public class TournamentController {

    private final TournamentService service;

    public TournamentController(TournamentService service) {
        this.service = service;
    }

    @GetMapping
    public List<TournamentDto.Response> list(@CurrentUser String userId) {
        return service.list(userId);
    }

    @GetMapping("/{id}")
    public TournamentDto.Response get(@CurrentUser String userId, @PathVariable UUID id) {
        return service.get(userId, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TournamentDto.Response create(@CurrentUser String userId, @Valid @RequestBody TournamentDto.Request request) {
        return service.create(userId, request, null);
    }

    @PutMapping("/{id}")
    public TournamentDto.Response update(@CurrentUser String userId, @PathVariable UUID id, @Valid @RequestBody TournamentDto.Request request) {
        return service.update(userId, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentUser String userId, @PathVariable UUID id) {
        service.delete(userId, id);
    }

    /** Replaces the participating teams. */
    @PutMapping("/{id}/teams")
    public TournamentDto.Response setTeams(@CurrentUser String userId, @PathVariable UUID id, @RequestBody List<UUID> teamIds) {
        return service.setTeams(userId, id, teamIds);
    }

    @GetMapping("/{id}/standings")
    public List<TournamentDto.Standing> standings(@CurrentUser String userId, @PathVariable UUID id) {
        return service.standings(userId, id);
    }
}
