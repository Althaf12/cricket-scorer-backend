package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.model.Match;
import com.eternivity.cricketscorer.repository.MatchAccessRepository;
import com.eternivity.cricketscorer.repository.MatchRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ScorerLeaseServiceTest {

    @Test
    void singleLeasePreventsSecondActiveScorer() {
        UUID matchId = UUID.randomUUID();
        String ownerId = UUID.randomUUID().toString();
        MatchRepository matchRepository = mock(MatchRepository.class);
        Match match = new Match();
        match.setId(matchId);
        match.setOwnerId(ownerId);
        when(matchRepository.findByIdAndDeletedFalse(matchId)).thenReturn(Optional.of(match));

        ScorerLeaseService service = new ScorerLeaseService(
                matchRepository,
                mock(MatchAccessRepository.class),
                mock(MatchAccessService.class));

        service.acquire(matchId, ownerId, null);
        assertThrows(RuntimeException.class, () -> service.acquire(matchId, ownerId, null));
    }

    @Test
    void ownerCannotAcquireAnotherOwnersMatch() {
        UUID matchId = UUID.randomUUID();
        MatchRepository matchRepository = mock(MatchRepository.class);
        Match match = new Match();
        match.setId(matchId);
        match.setOwnerId(UUID.randomUUID().toString());
        when(matchRepository.findByIdAndDeletedFalse(matchId)).thenReturn(Optional.of(match));

        ScorerLeaseService service = new ScorerLeaseService(
                matchRepository,
                mock(MatchAccessRepository.class),
                mock(MatchAccessService.class));

        assertThrows(RuntimeException.class,
                () -> service.acquire(matchId, UUID.randomUUID().toString(), null));
    }

    @Test
    void ownerCanAcquireOwnedMatch() {
        UUID matchId = UUID.randomUUID();
        String ownerId = UUID.randomUUID().toString();
        MatchRepository matchRepository = mock(MatchRepository.class);
        Match match = new Match();
        match.setId(matchId);
        match.setOwnerId(ownerId);
        when(matchRepository.findByIdAndDeletedFalse(matchId)).thenReturn(Optional.of(match));

        ScorerLeaseService service = new ScorerLeaseService(
                matchRepository,
                mock(MatchAccessRepository.class),
                mock(MatchAccessService.class));

        assertTrue(service.acquire(matchId, ownerId, null).containsKey("sessionId"));
    }

    @Test
    void handoverReturnsANewSession() {
        UUID matchId = UUID.randomUUID();
        String ownerId = UUID.randomUUID().toString();
        MatchRepository matchRepository = mock(MatchRepository.class);
        Match match = new Match();
        match.setId(matchId);
        match.setOwnerId(ownerId);
        when(matchRepository.findByIdAndDeletedFalse(matchId)).thenReturn(Optional.of(match));

        ScorerLeaseService service = new ScorerLeaseService(
                matchRepository,
                mock(MatchAccessRepository.class),
                mock(MatchAccessService.class));

        String current = service.acquire(matchId, ownerId, null).get("sessionId").toString();
        String next = service.handover(matchId, current, ownerId).get("sessionId").toString();

        assertTrue(next.length() > 0);
        assertTrue(!current.equals(next));
    }
}
