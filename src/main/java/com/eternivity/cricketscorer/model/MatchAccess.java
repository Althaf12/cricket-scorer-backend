package com.eternivity.cricketscorer.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Access control for a match. Supports:
 * - Guest-created cloud matches scored with a secure scorer credential (hashed).
 * - Public read-only viewing via a public viewing token (hashed).
 *
 * Tokens are NEVER stored in plaintext and NEVER returned by public endpoints.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "cricket_match_access",
       uniqueConstraints = @UniqueConstraint(columnNames = {"match_id"}))
public class MatchAccess {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "match_access_id")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    /** SHA-256 hash of the scorer credential. Null for owner-scored matches. */
    @Column(name = "scorer_credential_hash", length = 64)
    private String scorerCredentialHash;

    /** SHA-256 hash of the public viewing token. Null until a public link is created. */
    @Column(name = "public_viewing_token_hash", length = 64)
    private String publicViewingTokenHash;

    @Column(name = "scorer_owner_id", length = 36)
    private String scorerOwnerId;

    @Column(name = "access_status", nullable = false, length = 20)
    private String accessStatus = "ACTIVE";

    @Column(name = "expires_at")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime expiresAt;

    @Column(name = "revoked_at")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime revokedAt;

    @Column(name = "link_version", nullable = false)
    private int linkVersion = 1;

    @Column(name = "created_at", nullable = false)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}