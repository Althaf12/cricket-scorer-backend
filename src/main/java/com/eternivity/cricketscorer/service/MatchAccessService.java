package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.exception.ResourceNotFoundException;
import com.eternivity.cricketscorer.model.Match;
import com.eternivity.cricketscorer.model.MatchAccess;
import com.eternivity.cricketscorer.repository.MatchAccessRepository;
import com.eternivity.cricketscorer.repository.MatchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class MatchAccessService {

    private final MatchRepository matchRepository;
    private final MatchAccessRepository matchAccessRepository;

    public MatchAccessService(MatchRepository matchRepository, MatchAccessRepository matchAccessRepository) {
        this.matchRepository = matchRepository;
        this.matchAccessRepository = matchAccessRepository;
    }

    @Transactional
    public String createPublicLink(String ownerId, UUID matchId) {
        Match match = matchRepository.findByOwnerIdAndIdAndDeletedFalse(ownerId, matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match", "id", matchId));
        String rawToken = randomToken();
        MatchAccess access = matchAccessRepository.findByMatch_Id(matchId).orElseGet(MatchAccess::new);
        access.setMatch(match);
        access.setPublicViewingTokenHash(hash(rawToken));
        access.setAccessStatus("ACTIVE");
        matchAccessRepository.save(access);
        return rawToken;
    }

    @Transactional
    public void setScorerCredential(Match match, String rawCredential) {
        MatchAccess access = matchAccessRepository.findByMatch_Id(match.getId()).orElseGet(MatchAccess::new);
        access.setMatch(match);
        access.setScorerCredentialHash(hash(rawCredential));
        access.setAccessStatus("ACTIVE");
        matchAccessRepository.save(access);
    }

    @Transactional
    public void revokeScorerAccess(UUID matchId) {
        MatchAccess access = matchAccessRepository.findByMatch_Id(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match access", "matchId", matchId));
        access.setScorerCredentialHash(null);
        access.setRevokedAt(java.time.LocalDateTime.now());
        access.setAccessStatus("REVOKED");
        matchAccessRepository.save(access);
    }

    public String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private String randomToken() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
