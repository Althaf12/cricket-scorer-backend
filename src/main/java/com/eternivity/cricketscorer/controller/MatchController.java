package com.eternivity.cricketscorer.controller;

import com.eternivity.cricketscorer.dto.MatchDto;
import com.eternivity.cricketscorer.security.AuthenticatedUserService;
import com.eternivity.cricketscorer.service.MatchService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/matches")
public class MatchController {

    private final MatchService matchService;
    private final AuthenticatedUserService authenticatedUserService;

    public MatchController(MatchService matchService, AuthenticatedUserService authenticatedUserService) {
        this.matchService = matchService;
        this.authenticatedUserService = authenticatedUserService;
    }

    private String ownerId() { return authenticatedUserService.getCurrentUserId(); }

    @GetMapping
    public ResponseEntity<List<MatchDto.Response>> list() { return ResponseEntity.ok(matchService.list(ownerId())); }

    @GetMapping("/{id}")
    public ResponseEntity<MatchDto.Response> get(@PathVariable UUID id) { return ResponseEntity.ok(matchService.get(ownerId(), id)); }

    @PostMapping
    public ResponseEntity<MatchDto.Response> create(@RequestBody MatchDto.Request request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(matchService.create(ownerId(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<MatchDto.Response> update(@PathVariable UUID id, @RequestBody MatchDto.Request request) {
        return ResponseEntity.ok(matchService.update(ownerId(), id, request));
    }

    @PostMapping("/{id}/status")
    public ResponseEntity<MatchDto.Response> status(@PathVariable UUID id, @RequestParam String value) {
        return ResponseEntity.ok(matchService.transition(ownerId(), id, value));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        matchService.delete(ownerId(), id);
        return ResponseEntity.noContent().build();
    }
}
