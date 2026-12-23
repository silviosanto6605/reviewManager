package com.silviosanto.reviewManager.dto;

import com.silviosanto.reviewManager.model.SpotifyAlbum;

/** Un'altra edizione salvata dello stesso disco. */
public record SpotifyEditionDto(Long id, String spotifyId, String albumName, int totalTracks) {

    public static SpotifyEditionDto fromEntity(SpotifyAlbum album) {
        return new SpotifyEditionDto(album.getId(), album.getSpotifyId(), album.getAlbumName(), album.getTotalTracks());
    }
}
