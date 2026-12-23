package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.exception.ResourceNotFoundException;
import com.eternivity.cricketscorer.model.Match;
import com.eternivity.cricketscorer.model.MatchAccess;
import com.eternivity.cricketscorer.model.User;
import com.eternivity.cricketscorer.repository.MatchAccessRepository;
import com.eternivity.cricketscorer.repository.MatchRepository;
import com.eternivity.cricketscorer.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Public live links. The token is derived from a server secret, so the owner can be shown the same
 * link again although the database only holds its hash. Raising linkVersion retires the old link.
 * If the secret changes, links stop working until the owner opens the share sheet, which renews them.
 */
@Service
@Transactional
public class MatchAccessService {

    private static final String ACTIVE = "ACTIVE";
    private static final String REVOKED = "REVOKED";

    private final MatchRepository matches;
    private final MatchAccessRepository access;
    private final UserRepository users;
    private final String secret;

    public MatchAccessService(MatchRepository matches, MatchAccessRepository access, UserRepository users,
                              @Value("${app.public-link.secret:${jwt.secret}}") String secret) {
        this.matches = matches;
        this.access = access;
        this.users = users;
        this.secret = secret;
    }

    /** The current token, or null when the match is not shared. Also renews the stored hash after a secret change. */
    public String current(String ownerId, UUID matchId) {
        owned(ownerId, matchId);
        return access.findByMatch_Id(matchId).filter(a -> ACTIVE.equals(a.getAccessStatus())).map(entry -> {
            String token = token(entry);
            entry.setPublicViewingTokenHash(hash(token));
            return token;
        }).orElse(null);
    }

    /** Shares the match. Returns the existing link if there is one, unless a fresh one is asked for. */
    public String share(String ownerId, UUID matchId, boolean fresh) {
        Match match = owned(ownerId, matchId);
        MatchAccess entry = access.findByMatch_Id(matchId).orElse(null);
        if (entry == null) {
            entry = new MatchAccess();
            entry.setMatch(match);
            entry.setScorerOwnerId(ownerId);
            entry = access.saveAndFlush(entry);
        } else if (fresh || !ACTIVE.equals(entry.getAccessStatus())) {
            entry.setLinkVersion(entry.getLinkVersion() + 1);
        }
        String token = token(entry);
        entry.setAccessStatus(ACTIVE);
        entry.setRevokedAt(null);
        entry.setPublicViewingTokenHash(hash(token));
        return token;
    }

    public void revoke(String ownerId, UUID matchId) {
        owned(ownerId, matchId);
        access.findByMatch_Id(matchId).ifPresent(entry -> {
            entry.setAccessStatus(REVOKED);
            entry.setRevokedAt(java.time.LocalDateTime.now());
            entry.setPublicViewingTokenHash(null);
        });
    }

    /** Finds the match for a public link. Wrong, old and revoked links all look the same: not found. */
    @Transactional(readOnly = true)
    public Match resolve(String token) {
        return access.findByPublicViewingTokenHash(hash(token))
                .filter(a -> ACTIVE.equals(a.getAccessStatus()))
                .flatMap(a -> matches.findByIdAndDeletedFalse(a.getMatch().getId()))
                .filter(m -> m.getOwnerId() == null || users.findById(m.getOwnerId())
                        .filter(u -> User.CLOSING.equals(u.getStatus())).isEmpty())
                .orElseThrow(() -> new ResourceNotFoundException("This live link is not active"));
    }

    private Match owned(String ownerId, UUID matchId) {
        return matches.findByOwnerIdAndIdAndDeletedFalse(ownerId, matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match", "id", matchId));
    }

    private String token(MatchAccess entry) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(("cricket-live-link:" + secret).getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] full = mac.doFinal((entry.getId() + ":" + entry.getLinkVersion()).getBytes(StandardCharsets.UTF_8));
            // 18 bytes is plenty to be unguessable and keeps the link and QR code short.
            return Base64.getUrlEncoder().withoutPadding().encodeToString(java.util.Arrays.copyOf(full, 18));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
