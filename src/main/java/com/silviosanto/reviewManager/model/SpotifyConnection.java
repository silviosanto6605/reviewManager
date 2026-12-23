package com.silviosanto.reviewManager.model;

import jakarta.persistence.*;

import java.time.Instant;

/** Collegamento all'account Spotify: l'app ha un solo utente, quindi una sola riga. */
@Entity
@Table(name = "spotify_connection")
public class SpotifyConnection {

    public static final long SINGLE_ID = 1L;

    @Id
    private Long id = SINGLE_ID;

    /** Cifrato. Nullo quando Spotify lo ha rifiutato e serve un nuovo login. */
    @Column(length = 4000)
    private String encryptedRefreshToken;

    private String scope;

    private String displayName;

    @Column(length = 1000)
    private String avatarUrl;

    private Instant authorizedAt;

    private Instant lastSyncAt;

    public Long getId() {
        return id;
    }

    public String getEncryptedRefreshToken() {
        return encryptedRefreshToken;
    }

    public void setEncryptedRefreshToken(String encryptedRefreshToken) {
        this.encryptedRefreshToken = encryptedRefreshToken;
    }

    public String getScope() {
        return scope;
    }

    public void setScope(String scope) {
        this.scope = scope;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public void setAvatarUrl(String avatarUrl) {
        this.avatarUrl = avatarUrl;
    }

    public Instant getAuthorizedAt() {
        return authorizedAt;
    }

    public void setAuthorizedAt(Instant authorizedAt) {
        this.authorizedAt = authorizedAt;
    }

    public Instant getLastSyncAt() {
        return lastSyncAt;
    }

    public void setLastSyncAt(Instant lastSyncAt) {
        this.lastSyncAt = lastSyncAt;
    }
}
