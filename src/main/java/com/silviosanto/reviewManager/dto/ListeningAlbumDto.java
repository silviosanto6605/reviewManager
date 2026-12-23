package com.silviosanto.reviewManager.dto;

import com.silviosanto.reviewManager.model.MatchDecision;

import java.time.Instant;
import java.util.List;

public record ListeningAlbumDto(
        Long id,
        String spotifyId,
        String albumName,
        String artistName,
        String urlCover,
        int totalTracks,
        Instant savedAt,
        Integer streamCount,
        ListeningCategory category,
        MatchDecision matchDecision,
        AlbumResponseDto review,
        List<AlbumResponseDto> candidates
) {
}
