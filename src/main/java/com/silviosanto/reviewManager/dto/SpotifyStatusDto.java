package com.silviosanto.reviewManager.dto;

import java.time.Instant;

public record SpotifyStatusDto(
        boolean configured,
        boolean connected,
        /** Indirizzo da cui aprire l'app per il login: lo stesso host e porta del redirect URI. */
        String loginUrl,
        String displayName,
        String avatarUrl,
        Instant expiresAt,
        Instant lastSyncAt
) {
}
