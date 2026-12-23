package com.silviosanto.reviewManager.service;

import org.junit.jupiter.api.Test;

import static com.silviosanto.reviewManager.service.AlbumTitleNormalizer.*;
import static org.assertj.core.api.Assertions.assertThat;

class AlbumTitleNormalizerTest {

    @Test
    void editionSuffixesAreRemoved() {
        for (String title : new String[]{"Album X", "Album X (Deluxe Edition)", "Album X [2011 Remaster]",
                "Album X - Remastered 2009", "Album X (Super Deluxe) [Remastered]", "Album X Deluxe",
                "ALBUM X (20th Anniversary Edition)"}) {
            assertThat(titleKey(title)).as(title).isEqualTo("album x");
        }
    }

    @Test
    void differentRecordingsStayDistinct() {
        assertThat(titleKey("Album X (Live)")).isEqualTo("album x live");
        assertThat(titleKey("Album X (Live) [Deluxe Edition]")).isEqualTo("album x live");
        assertThat(titleKey("Album X (Taylor's Version)")).isEqualTo("album x taylors version");
        assertThat(titleKey("Album X (Remixed & Remastered)")).isNotEqualTo("album x");
        assertThat(looseTitleKey("Album X (Live)")).isEqualTo("album x");
    }

    @Test
    void subtitlesThatAreNotEditionsAreKept() {
        assertThat(titleKey("Album (Blue)")).isEqualTo("album blue");
        assertThat(titleKey("Alive")).isEqualTo("alive");
    }

    @Test
    void titlesNeverBecomeEmpty() {
        assertThat(titleKey("(Deluxe)")).isEqualTo("deluxe");
        assertThat(titleKey("÷")).isEqualTo("÷");
        assertThat(titleKey("( )")).isNotEmpty();
    }

    @Test
    void accentsAndNonLatinScripts() {
        assertThat(normalize("Perché  No?")).isEqualTo("perche no");
        assertThat(normalize("音楽")).isEqualTo("音楽");
    }

    @Test
    void artistKeyIgnoresArticlesConnectorsAndOrder() {
        assertThat(artistKey("The Beatles")).isEqualTo(artistKey("Beatles"));
        assertThat(artistKey("Anna & Bruno")).isEqualTo(artistKey("Bruno, Anna"));
        assertThat(artistKey("The The")).isEqualTo("the the");
    }
}
