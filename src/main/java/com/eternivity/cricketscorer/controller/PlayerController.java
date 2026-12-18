package com.eternivity.cricketscorer.controller;

import com.eternivity.cricketscorer.dto.PlayerDto;
import com.eternivity.cricketscorer.security.AuthenticatedUserService;
import com.eternivity.cricketscorer.service.PlayerService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/players")
public class PlayerController {

    private final PlayerService playerService;
    private final AuthenticatedUserService authenticatedUserService;

    public PlayerController(PlayerService playerService, AuthenticatedUserService authenticatedUserService) {
        this.playerService = playerService;
        this.authenticatedUserService = authenticatedUserService;
    }

    private String ownerId() { return authenticatedUserService.getCurrentUserId(); }

    @GetMapping
    public ResponseEntity<List<PlayerDto.Response>> list() { return ResponseEntity.ok(playerService.list(ownerId())); }

    @GetMapping("/{id}")
    public ResponseEntity<PlayerDto.Response> get(@PathVariable UUID id) { return ResponseEntity.ok(playerService.get(ownerId(), id)); }

    @PostMapping
    public ResponseEntity<PlayerDto.Response> create(@RequestBody PlayerDto.Request request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(playerService.create(ownerId(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<PlayerDto.Response> update(@PathVariable UUID id, @RequestBody PlayerDto.Request request) {
        return ResponseEntity.ok(playerService.update(ownerId(), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        playerService.delete(ownerId(), id);
        return ResponseEntity.noContent().build();
    }
}
