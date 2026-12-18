package com.eternivity.cricketscorer.controller;

import com.eternivity.cricketscorer.exception.AccessDeniedException;
import com.eternivity.cricketscorer.model.MatchAccess;
import com.eternivity.cricketscorer.repository.MatchAccessRepository;
import com.eternivity.cricketscorer.repository.MatchRepository;
import com.eternivity.cricketscorer.service.DeliveryService;
import com.eternivity.cricketscorer.service.LiveUpdateService;
import com.eternivity.cricketscorer.service.MatchAccessService;
import com.eternivity.cricketscorer.service.MatchService;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PublicMatchControllerTest {

    @Test
    void invalidPublicTokenIsRejected() {
        MatchAccessRepository accessRepository = mock(MatchAccessRepository.class);
        MatchAccessService accessService = mock(MatchAccessService.class);
        when(accessService.hash(anyString())).thenReturn("hashed-token");
        when(accessRepository.findByPublicViewingTokenHash("hashed-token")).thenReturn(Optional.empty());

        PublicMatchController controller = new PublicMatchController(
                accessRepository,
                mock(MatchRepository.class),
                mock(MatchService.class),
                mock(DeliveryService.class),
                accessService,
                mock(LiveUpdateService.class));

        assertThrows(AccessDeniedException.class, () -> controller.summary("invalid-token"));
    }

    @Test
    void revokedPublicAccessIsRejected() {
        MatchAccessRepository accessRepository = mock(MatchAccessRepository.class);
        MatchAccessService accessService = mock(MatchAccessService.class);
        when(accessService.hash(anyString())).thenReturn("hashed-token");
        MatchAccess access = new MatchAccess();
        access.setAccessStatus("REVOKED");
        access.setRevokedAt(LocalDateTime.now());
        when(accessRepository.findByPublicViewingTokenHash("hashed-token")).thenReturn(Optional.of(access));

        PublicMatchController controller = new PublicMatchController(
                accessRepository,
                mock(MatchRepository.class),
                mock(MatchService.class),
                mock(DeliveryService.class),
                accessService,
                mock(LiveUpdateService.class));

        assertThrows(AccessDeniedException.class, () -> controller.summary("revoked-token"));
    }
}
