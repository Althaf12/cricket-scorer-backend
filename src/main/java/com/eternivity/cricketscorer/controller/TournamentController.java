package com.eternivity.cricketscorer.controller;

import com.eternivity.cricketscorer.dto.TournamentDto;
import com.eternivity.cricketscorer.security.AuthenticatedUserService;
import com.eternivity.cricketscorer.service.TournamentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tournaments")
public class TournamentController {

    private final TournamentService tournamentService;
    private final AuthenticatedUserService authenticatedUserService;

    public TournamentController(TournamentService tournamentService, AuthenticatedUserService authenticatedUserService) {
        this.tournamentService = tournamentService;
        this.authenticatedUserService = authenticatedUserService;
    }

    private String ownerId() { return authenticatedUserService.getCurrentUserId(); }

    @GetMapping
    public ResponseEntity<List<TournamentDto.Response>> list() { return ResponseEntity.ok(tournamentService.list(ownerId())); }

    @GetMapping("/{id}")
    public ResponseEntity<TournamentDto.Response> get(@PathVariable UUID id) { return ResponseEntity.ok(tournamentService.get(ownerId(), id)); }

    @PostMapping
    public ResponseEntity<TournamentDto.Response> create(@RequestBody TournamentDto.Request request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(tournamentService.create(ownerId(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TournamentDto.Response> update(@PathVariable UUID id, @RequestBody TournamentDto.Request request) {
        return ResponseEntity.ok(tournamentService.update(ownerId(), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        tournamentService.delete(ownerId(), id);
        return ResponseEntity.noContent().build();
    }
}
