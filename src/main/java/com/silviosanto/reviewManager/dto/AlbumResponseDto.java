package com.silviosanto.reviewManager.dto;

import com.silviosanto.reviewManager.model.Album;

import java.time.LocalDate;

public record AlbumResponseDto(
        Long id,
        String albumName,
        String artistName,
        LocalDate listenDate,
        Double mark,
        String urlCover,
        String genreName,
        String ownedFormat
) {

    public static AlbumResponseDto fromEntity(Album album){
        return new AlbumResponseDto(
                album.getId(),
                album.getAlbumName(),
                album.getArtistName(),
                album.getListenDate(),
                album.getMark(),
                album.getUrlCover(),
                album.getGenre() != null ? album.getGenre().getName() : null,
                album.getOwnedFormat()
        );
    }

}
