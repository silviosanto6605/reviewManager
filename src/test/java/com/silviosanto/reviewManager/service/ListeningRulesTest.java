package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.client.ListenedAlbum;
import com.silviosanto.reviewManager.model.Album;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.silviosanto.reviewManager.dto.ListeningCategory.*;
import static com.silviosanto.reviewManager.service.ListeningService.categorize;
import static org.assertj.core.api.Assertions.assertThat;

class ListeningRulesTest {

    @Test
    void thresholdIsSeventyPercentOfTracks() {
        assertThat(categorize(null, 7, 10, null)).isEqualTo(LISTENED);
        assertThat(categorize(null, 6, 10, null)).isEqualTo(NEVER_LISTENED);
        assertThat(categorize(null, 0, 0, null)).isEqualTo(NEVER_LISTENED);
        assertThat(categorize(null, null, 10, null)).isEqualTo(UNKNOWN);
    }

    @Test
    void onlyMarkedAlbumsAreReviewed() {
        Album album = new Album();
        assertThat(categorize(album, 0, 10, null)).isEqualTo(LISTENED);
        album.setMark(0.0);
        assertThat(categorize(album, 0, 10, null)).isEqualTo(REVIEWED);
    }

    @Test
    void editionsAreSummedOnlyOnce() {
        ListeningCounter counter = new ListeningCounter(List.of(
                new ListenedAlbum(1, "Album X", "Band", List.of("sp1", "sp2"), 10),
                new ListenedAlbum(2, "Album X (Deluxe)", "The Band", List.of("sp3"), 5),
                new ListenedAlbum(3, "Album X (Live)", "Band", List.of("sp4"), 100)));

        assertThat(counter.countStreams("sp1", "Album X", "Band")).isEqualTo(15);
        assertThat(counter.countStreams("sp2", "Titolo tradotto", "Band")).isEqualTo(10);
        assertThat(counter.countStreams("new", "Altro", "Band")).isZero();
    }
}
