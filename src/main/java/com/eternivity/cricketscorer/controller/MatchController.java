package com.eternivity.cricketscorer.controller;

import com.eternivity.cricketscorer.dto.MatchRequest;
import com.eternivity.cricketscorer.dto.MatchView;
import com.eternivity.cricketscorer.security.CurrentUser;
import com.eternivity.cricketscorer.service.MatchAccessService;
import com.eternivity.cricketscorer.service.MatchService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/matches")
public class MatchController {

    private final MatchService service;
    private final MatchAccessService access;

    public MatchController(MatchService service, MatchAccessService access) {
        this.service = service;
        this.access = access;
    }

    @GetMapping
    public List<MatchView> list(@CurrentUser String userId) {
        return service.list(userId);
    }

    @GetMapping("/{id}")
    public MatchView get(@CurrentUser String userId, @PathVariable UUID id) {
        return service.get(userId, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MatchView create(@CurrentUser String userId, @Valid @RequestBody MatchRequest request) {
        return service.create(userId, request, null);
    }

    @PutMapping("/{id}")
    public MatchView update(@CurrentUser String userId, @PathVariable UUID id, @Valid @RequestBody MatchRequest request) {
        return service.update(userId, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentUser String userId, @PathVariable UUID id) {
        service.delete(userId, id);
    }

    /** token is null when the match is not shared. */
    @GetMapping("/{id}/public-link")
    public Map<String, String> publicLink(@CurrentUser String userId, @PathVariable UUID id) {
        return Collections.singletonMap("token", access.current(userId, id));
    }

    @PostMapping("/{id}/public-link")
    public Map<String, String> share(@CurrentUser String userId, @PathVariable UUID id,
                                     @RequestParam(defaultValue = "false") boolean fresh) {
        return Map.of("token", access.share(userId, id, fresh));
    }

    @DeleteMapping("/{id}/public-link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void stopSharing(@CurrentUser String userId, @PathVariable UUID id) {
        access.revoke(userId, id);
    }
}
