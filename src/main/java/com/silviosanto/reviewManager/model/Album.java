package com.silviosanto.reviewManager.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;

@Entity
@Table(name = "albums")
public class Album {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    private String urlCover;

    @NotBlank(message = "Il nome dell'album non può essere vuoto")
    @Column(nullable = false)
    private String albumName;

    @NotBlank(message = "Il nome dell'artista non può essere vuoto")
    @Column(nullable = false)
    private String artistName;

    @PastOrPresent(message = "La data di ascolto non può essere nel futuro")
    private LocalDate listenDate;

    @Min(value = 0, message = "Il voto minimo è 0")
    @Max(value = 10, message = "Il voto massimo è 10")
    private Double mark;

    @ManyToOne
    @JoinColumn(name = "genere_id")
    private Genre genre;

    private String formatoPossesso;

    public String getUrlCover() {
        return urlCover;
    }

    public void setUrlCover(String urlCover) {
        this.urlCover = urlCover;
    }

    public String getAlbumName() {
        return albumName;
    }

    public void setAlbumName(String albumName) {
        this.albumName = albumName;
    }

    public String getArtistName() {
        return artistName;
    }

    public void setArtistName(String artistName) {
        this.artistName = artistName;
    }

    public LocalDate getListenDate() {
        return listenDate;
    }

    public void setListenDate(LocalDate listenDate) {
        this.listenDate = listenDate;
    }

    public Double getMark() {
        return mark;
    }

    public void setMark(Double mark) {
        this.mark = mark;
    }

    public Genre getGenre() {
        return genre;
    }

    public void setGenre(Genre genre) {
        this.genre = genre;
    }

    public String getFormatoPossesso() {
        return formatoPossesso;
    }

    public Long getId() {
        return id;
    }

    public void setFormatoPossesso(String formatoPossesso) {
        this.formatoPossesso = formatoPossesso;
    }
}
