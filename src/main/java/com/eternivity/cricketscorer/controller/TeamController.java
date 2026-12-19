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
@RequestMapping("/api/v1/teams")
public class TeamController {

    private final TeamService service;

    public TeamController(TeamService service) {
        this.service = service;
    }

    @GetMapping
    public List<TeamDto.Response> list(@CurrentUser String userId) {
        return service.list(userId);
    }

    @GetMapping("/{id}")
    public TeamDto.Response get(@CurrentUser String userId, @PathVariable UUID id) {
        return service.get(userId, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TeamDto.Response create(@CurrentUser String userId, @Valid @RequestBody TeamDto.Request request) {
        return service.create(userId, request, null);
    }

    @PutMapping("/{id}")
    public TeamDto.Response update(@CurrentUser String userId, @PathVariable UUID id, @Valid @RequestBody TeamDto.Request request) {
        return service.update(userId, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentUser String userId, @PathVariable UUID id) {
        service.delete(userId, id);
    }

    /** Replaces the roster. */
    @PutMapping("/{id}/players")
    public TeamDto.Response setPlayers(@CurrentUser String userId, @PathVariable UUID id,
                                       @RequestBody List<TeamDto.@Valid Member> members) {
        return service.setPlayers(userId, id, members);
    }
}
