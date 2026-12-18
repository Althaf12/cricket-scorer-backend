package com.eternivity.cricketscorer.controller;

import com.eternivity.cricketscorer.dto.InningsDto;
import com.eternivity.cricketscorer.service.InningsService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/matches/{matchId}/innings")
public class InningsController {

    private final InningsService inningsService;

    public InningsController(InningsService inningsService) {
        this.inningsService = inningsService;
    }

    @GetMapping
    public ResponseEntity<List<InningsDto.Response>> list(@PathVariable UUID matchId) {
        return ResponseEntity.ok(inningsService.list(matchId));
    }

    @PostMapping
    public ResponseEntity<InningsDto.Response> create(@PathVariable UUID matchId, @RequestBody InningsDto.Request request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(inningsService.create(matchId, request));
    }
}
