package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.SpotifyAlbum;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AlbumMatcherTest {

    private static Album review(String title, String artist, Double mark) {
        Album album = new Album();
        album.setAlbumName(title);
        album.setArtistName(artist);
        album.setMark(mark);
        return album;
    }

    private static SpotifyAlbum saved(String title, String... artists) {
        SpotifyAlbum album = new SpotifyAlbum("id");
        album.setAlbumName(title);
        album.setArtistName(String.join(", ", artists));
        album.setPrimaryArtist(artists[0]);
        return album;
    }

    private static AlbumMatcher.Match match(SpotifyAlbum album, Album... reviews) {
        return new AlbumMatcher(List.of(reviews)).match(album);
    }

    @Test
    void deluxeEditionMatchesTheReviewAutomatically() {
        Album review = review("Album X", "The Band", 8.0);
        assertThat(match(saved("Album X (Deluxe)", "Band"), review).review()).isSameAs(review);
    }

    @Test
    void sameTitleByAnotherArtistIsNotAMatch() {
        AlbumMatcher.Match result = match(saved("Greatest Hits", "Band A1"), review("Greatest Hits", "Group B2", 7.0));
        assertThat(result.review()).isNull();
        assertThat(result.candidates()).isEmpty();
    }

    @Test
    void liveVersionIsDoubtful() {
        Album review = review("Album X", "Band", 8.0);
        AlbumMatcher.Match result = match(saved("Album X (Live)", "Band"), review);
        assertThat(result.review()).isNull();
        assertThat(result.candidates()).containsExactly(review);
    }

    @Test
    void typoIsDoubtful() {
        assertThat(match(saved("Midnight Gardens", "Band"), review("Midnigt Gardens", "Band", 8.0)).candidates()).hasSize(1);
    }

    @Test
    void numberedAlbumsAreNotConfused() {
        assertThat(match(saved("Album II", "Band"), review("Album III", "Band", 8.0)).candidates()).isEmpty();
        assertThat(match(saved("Songs Vol. 1", "Band"), review("Songs Vol. 2", "Band", 8.0)).candidates()).isEmpty();
        assertThat(match(saved("Album II", "Band"), review("Album", "Band", 8.0)).candidates()).isEmpty();
    }

    @Test
    void collaborationReviewedUnderSecondArtistIsDoubtful() {
        assertThat(match(saved("Album X", "Anna", "Bruno"), review("Album X", "Bruno", 8.0)).candidates()).hasSize(1);
        assertThat(match(saved("Album X", "Anna", "Bruno"), review("Album X", "Bruno & Anna", 8.0)).review()).isNotNull();
    }

    @Test
    void exactEditionWinsWhenBothAreReviewed() {
        Album standard = review("Album X", "Band", 7.0);
        Album deluxe = review("Album X (Deluxe)", "Band", 8.0);
        assertThat(match(saved("Album X (Deluxe)", "Band"), standard, deluxe).review()).isSameAs(deluxe);
        assertThat(match(saved("Album X (Remastered)", "Band"), standard, deluxe).candidates()).containsExactly(standard, deluxe);
    }

    @Test
    void userDecisionsWin() {
        Album review = review("Album X", "Band", 8.0);
        SpotifyAlbum album = saved("Album X (Live)", "Band");
        album.confirmReview(review);
        assertThat(match(album, review).review()).isSameAs(review);

        album.rejectReviews(List.of());
        assertThat(match(album, review).review()).isNull();
        assertThat(match(album, review).candidates()).isEmpty();

        album.clearDecision();
        assertThat(match(album, review).candidates()).hasSize(1);
    }

    @Test
    void sameWordsWrittenDifferentlyMatch() {
        Album volume = review("Vol. 2", "Band", 8.0);
        assertThat(match(saved("Vol.II", "Band"), volume).review()).isSameAs(volume);
        assertThat(match(saved("Vol.III", "Band"), volume).review()).isNull();

        Album street = review("Exile on Main St.", "Band", 8.0);
        assertThat(match(saved("Exile On Main Street (2010 Re-Mastered)", "Band"), street).review()).isSameAs(street);
    }
}
