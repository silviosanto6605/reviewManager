package com.silviosanto.reviewManager.model;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import org.hibernate.annotations.BatchSize;

import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * Album salvato su Spotify. Sta fuori da "albums", che contiene solo le recensioni.
 * La categoria (recensito, ascoltato, mai sentito) è calcolata alla lettura, non salvata.
 */
@Entity
@Table(name = "spotify_albums")
public class SpotifyAlbum {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String spotifyId;

    @Column(nullable = false, length = 1000)
    private String albumName;

    /** Tutti gli artisti, separati da virgola. */
    @Column(nullable = false, length = 1000)
    private String artistName;

    @Column(nullable = false, length = 500)
    private String primaryArtist;

    @Column(length = 1000)
    private String urlCover;

    private int totalTracks;

    private Instant savedAt;

    /** Ascolti di brani secondo stats.fm. Nullo = mai letto, diverso da zero. */
    private Integer streamCount;

    // VARCHAR e non ENUM: con ddl-auto=update un ENUM MySQL non accetterebbe nuovi valori.
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private MatchDecision matchDecision;

    /** Recensione confermata a mano. Se viene eliminata, il DB azzera il riferimento. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "album_id")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Album confirmedReview;

    /** Recensioni che l'utente ha escluso: non vengono più abbinate né proposte. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "spotify_excluded_reviews", joinColumns = @JoinColumn(name = "spotify_album_id"))
    @Column(name = "album_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    @BatchSize(size = 1000)
    private Set<Long> excludedReviews = new HashSet<>();

    /** Vero se l'utente vuole vederlo da solo, senza unirlo alle altre edizioni. */
    private Boolean keptSeparate;

    /** Scelta dell'utente che vince sugli ascolti di stats.fm. Nulla = decide stats.fm. */
    private Boolean listenedOverride;

    protected SpotifyAlbum() {
    }

    public SpotifyAlbum(String spotifyId) {
        this.spotifyId = spotifyId;
    }

    public Long getId() {
        return id;
    }

    public String getSpotifyId() {
        return spotifyId;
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

    public String getPrimaryArtist() {
        return primaryArtist;
    }

    public void setPrimaryArtist(String primaryArtist) {
        this.primaryArtist = primaryArtist;
    }

    public String getUrlCover() {
        return urlCover;
    }

    public void setUrlCover(String urlCover) {
        this.urlCover = urlCover;
    }

    public int getTotalTracks() {
        return totalTracks;
    }

    public void setTotalTracks(int totalTracks) {
        this.totalTracks = totalTracks;
    }

    public Instant getSavedAt() {
        return savedAt;
    }

    public void setSavedAt(Instant savedAt) {
        this.savedAt = savedAt;
    }

    public Integer getStreamCount() {
        return streamCount;
    }

    public void setStreamCount(Integer streamCount) {
        this.streamCount = streamCount;
    }

    public MatchDecision getMatchDecision() {
        return matchDecision;
    }

    public Album getConfirmedReview() {
        return confirmedReview;
    }

    public void confirmReview(Album review) {
        this.matchDecision = MatchDecision.CONFIRMED;
        this.confirmedReview = review;
        this.excludedReviews.clear();
    }

    /** Le recensioni aggiunte dopo questa scelta possono ancora essere abbinate. */
    public void rejectReviews(Collection<Long> proposed) {
        this.matchDecision = MatchDecision.REJECTED;
        this.confirmedReview = null;
        this.excludedReviews.addAll(proposed);
    }

    public void clearDecision() {
        this.matchDecision = null;
        this.confirmedReview = null;
        this.excludedReviews.clear();
    }

    public Set<Long> getExcludedReviews() {
        return excludedReviews;
    }

    public boolean isKeptSeparate() {
        return Boolean.TRUE.equals(keptSeparate);
    }

    public void setKeptSeparate(boolean keptSeparate) {
        this.keptSeparate = keptSeparate;
    }

    public Boolean getListenedOverride() {
        return listenedOverride;
    }

    public void setListenedOverride(Boolean listenedOverride) {
        this.listenedOverride = listenedOverride;
    }
}
