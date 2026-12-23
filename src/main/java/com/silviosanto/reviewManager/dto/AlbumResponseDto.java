package com.silviosanto.reviewManager.dto;

import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.PhysicalCopy;

import java.time.LocalDate;
import java.util.List;

public record AlbumResponseDto(
        Long id,
        String albumName,
        String artistName,
        LocalDate listenDate,
        Double mark,
        String urlCover,
        String genreName,
        String ownedFormat,
        String releaseDate,
        String coverColor,
        List<PhysicalCopy> copies
) {

    public AlbumResponseDto(Long id, String albumName, String artistName, LocalDate listenDate, Double mark,
                            String urlCover, String genreName, String ownedFormat) {
        this(id, albumName, artistName, listenDate, mark, urlCover, genreName, ownedFormat, null, null, List.of());
    }

    public static AlbumResponseDto fromEntity(Album album){
        return new AlbumResponseDto(
                album.getId(),
                album.getAlbumName(),
                album.getArtistName(),
                album.getListenDate(),
                album.getMark(),
                album.getUrlCover(),
                album.getGenre() != null ? album.getGenre().getName() : null,
                album.getOwnedFormat(),
                album.getReleaseDate(),
                album.getCoverColor(),
                List.copyOf(album.getCopies())
        );
    }

}
