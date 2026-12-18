package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.repository.MatchAccessRepository;
import com.eternivity.cricketscorer.repository.MatchRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.Mockito.mock;

class MatchAccessServiceTest {

    @Test
    void hashesTokensDeterministically() {
        MatchAccessService service = new MatchAccessService(mock(MatchRepository.class), mock(MatchAccessRepository.class));

        assertEquals(service.hash("same-token"), service.hash("same-token"));
        assertEquals(64, service.hash("same-token").length());
        assertNotEquals(service.hash("same-token"), service.hash("different-token"));
    }

    @Test
    void publicViewingAndScorerCredentialsUseSeparateHashes() {
        MatchAccessService service = new MatchAccessService(mock(MatchRepository.class), mock(MatchAccessRepository.class));
        String publicToken = "public-view-token";
        String scorerCredential = "separate-scorer-credential";

        assertNotEquals(service.hash(publicToken), service.hash(scorerCredential));
    }
}
