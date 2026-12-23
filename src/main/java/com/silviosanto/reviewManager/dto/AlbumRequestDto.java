package com.silviosanto.reviewManager.dto;

import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.Genre;
import com.silviosanto.reviewManager.model.PhysicalCopy;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;
import java.util.List;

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
        String ownedFormat,

        /** Assente: resta com'è. Vuota: va cercata in automatico. */
        String releaseDate,

        /** Tutti i supporti posseduti. Se manca, vale ownedFormat. */
        List<PhysicalCopy> copies
) {

    public AlbumRequestDto(String albumName, String artistName, LocalDate listenDate, Double mark,
                           String urlCover, String genreName, String ownedFormat, String releaseDate) {
        this(albumName, artistName, listenDate, mark, urlCover, genreName, ownedFormat, releaseDate, null);
    }

    public AlbumRequestDto(String albumName, String artistName, LocalDate listenDate, Double mark,
                           String urlCover, String genreName, String ownedFormat) {
        this(albumName, artistName, listenDate, mark, urlCover, genreName, ownedFormat, null, null);
    }

    public Album toEntity(Genre genre){
        Album album = new Album();
        album.setAlbumName(this.albumName());
        album.setArtistName(this.artistName());
        album.setListenDate(this.listenDate());
        album.setMark(this.mark());
        album.setUrlCover(this.urlCover());
        album.setGenre(genre);
        return album;
    }
}
