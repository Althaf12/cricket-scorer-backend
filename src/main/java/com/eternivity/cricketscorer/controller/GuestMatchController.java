package com.eternivity.cricketscorer.controller;

import com.eternivity.cricketscorer.dto.MatchDto;
import com.eternivity.cricketscorer.model.Match;
import com.eternivity.cricketscorer.repository.MatchRepository;
import com.eternivity.cricketscorer.service.MatchAccessService;
import com.eternivity.cricketscorer.service.MatchService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/guest/matches")
public class GuestMatchController {

    private final MatchService matchService;
    private final MatchRepository matchRepository;
    private final MatchAccessService matchAccessService;

    public GuestMatchController(MatchService matchService, MatchRepository matchRepository, MatchAccessService matchAccessService) {
        this.matchService = matchService;
        this.matchRepository = matchRepository;
        this.matchAccessService = matchAccessService;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody MatchDto.Request request) {
        MatchDto.Response response = matchService.create(null, request);
        Match match = matchRepository.findById(response.getId()).orElseThrow();
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        String credential = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        matchAccessService.setScorerCredential(match, credential);
        return ResponseEntity.status(201).body(Map.of("match", response, "scorerCredential", credential));
    }
}
