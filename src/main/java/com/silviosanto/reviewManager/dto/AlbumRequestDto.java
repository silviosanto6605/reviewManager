package com.silviosanto.reviewManager.dto;

import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.Genre;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;

public record AlbumRequestDto(

        @NotBlank(message = "Il nome dell'album non può essere vuoto")
        String albumName,

        @NotBlank(message = "Il nome dell'artista non può essere vuoto")
        String artistName,

        @PastOrPresent(message = "La data di ascolto non può essere nel futuro")
        LocalDate listenDate,

        @Min(value = 0, message = "Il voto minimo è 0")
        @Max(value = 10, message = "Il voto massimo è 10")
        Double mark,

        String urlCover,
        String genreName,
        String ownedFormat
) {

    public Album toEntity(Genre genre){
        Album album = new Album();
        album.setAlbumName(this.albumName());
        album.setArtistName(this.artistName());
        album.setListenDate(this.listenDate());
        album.setMark(this.mark());
        album.setUrlCover(this.urlCover());
        album.setGenre(genre);
        album.setOwnedFormat(this.ownedFormat());
        return album;
    }
}
