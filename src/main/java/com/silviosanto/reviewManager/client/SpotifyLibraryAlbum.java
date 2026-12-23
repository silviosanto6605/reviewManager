package com.silviosanto.reviewManager.client;

import java.time.Instant;
import java.util.List;

/** Un album salvato, ridotto ai soli campi che usiamo. */
public record SpotifyLibraryAlbum(
        String spotifyId,
        String name,
        List<String> artists,
        String urlCover,
        int totalTracks,
        Instant savedAt
) {
}
