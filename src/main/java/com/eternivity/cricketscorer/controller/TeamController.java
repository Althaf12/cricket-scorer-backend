package com.eternivity.cricketscorer.controller;

import com.eternivity.cricketscorer.dto.TeamDto;
import com.eternivity.cricketscorer.security.AuthenticatedUserService;
import com.eternivity.cricketscorer.service.TeamService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teams")
public class TeamController {

    private final TeamService teamService;
    private final AuthenticatedUserService authenticatedUserService;

    public TeamController(TeamService teamService, AuthenticatedUserService authenticatedUserService) {
        this.teamService = teamService;
        this.authenticatedUserService = authenticatedUserService;
    }

    private String ownerId() { return authenticatedUserService.getCurrentUserId(); }

    @GetMapping
    public ResponseEntity<List<TeamDto.Response>> list() { return ResponseEntity.ok(teamService.list(ownerId())); }

    @GetMapping("/{id}")
    public ResponseEntity<TeamDto.Response> get(@PathVariable UUID id) { return ResponseEntity.ok(teamService.get(ownerId(), id)); }

    @PostMapping
    public ResponseEntity<TeamDto.Response> create(@RequestBody TeamDto.Request request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(teamService.create(ownerId(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TeamDto.Response> update(@PathVariable UUID id, @RequestBody TeamDto.Request request) {
        return ResponseEntity.ok(teamService.update(ownerId(), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        teamService.delete(ownerId(), id);
        return ResponseEntity.noContent().build();
    }
}
