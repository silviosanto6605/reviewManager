package com.silviosanto.reviewManager.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;

import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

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

    /** Riassunto dei tipi posseduti ("Vinyl | CD"): lo leggono anche le versioni precedenti dell'app. */
    private String ownedFormat;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "album_copies", joinColumns = @JoinColumn(name = "album_id"))
    @OrderColumn(name = "copy_order")
    @OnDelete(action = OnDeleteAction.CASCADE)
    @BatchSize(size = 1000)
    private List<PhysicalCopy> copies = new ArrayList<>();

    /** Anche parziale: "1973", "1973-03" o "1973-03-28". */
    @Column(length = 10)
    private String releaseDate;

    // VARCHAR e non ENUM: con ddl-auto=update un ENUM MySQL non accetterebbe nuovi valori.
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private ReleaseSource releaseSource;

    /** Colore dominante della copertina (#rrggbb), oppure "none" se non si può ricavare. */
    @Column(length = 7)
    private String coverColor;

    public String getReleaseDate() {
        return releaseDate;
    }

    public ReleaseSource getReleaseSource() {
        return releaseSource;
    }

    /** null: da cercare in automatico. */
    public void setRelease(String releaseDate, ReleaseSource releaseSource) {
        this.releaseDate = releaseDate;
        this.releaseSource = releaseSource;
    }

    public String getCoverColor() {
        return coverColor;
    }

    public String getUrlCover() {
        return urlCover;
    }

    /** Se la copertina cambia, il suo colore va ricalcolato. */
    public void setUrlCover(String urlCover) {
        if (!Objects.equals(this.urlCover, urlCover)) coverColor = null;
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

    public String getOwnedFormat() {
        return ownedFormat;
    }

    public List<PhysicalCopy> getCopies() {
        return copies;
    }

    public void setCopies(List<PhysicalCopy> copies, String summary) {
        this.copies = new ArrayList<>(copies);
        this.ownedFormat = summary;
    }

    public Long getId() {
        return id;
    }

    public void setOwnedFormat(String ownedFormat) {
        this.ownedFormat = ownedFormat;
    }
}
