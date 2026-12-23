package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.client.CoverClient;
import com.silviosanto.reviewManager.client.ReleaseCandidate;
import com.silviosanto.reviewManager.client.Sleeper;
import com.silviosanto.reviewManager.dto.AlbumRequestDto;
import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.ReleaseSource;
import com.silviosanto.reviewManager.repository.AlbumRepository;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

/** Cataloghi finti su un server locale: nessuna richiesta esce dal computer. */
@SpringBootTest
@ActiveProfiles("test")
class AlbumEnrichmentIntegrationTest {

    private static HttpServer server;
    private static String musicBrainz;
    private static String itunes;
    private static int musicBrainzStatus;
    private static int itunesStatus;
    private static String lastQuery;

    @MockitoBean Sleeper sleeper;
    @MockitoBean CoverClient covers;
    @Autowired AlbumRepository albums;
    @Autowired AlbumService albumService;
    @Autowired AlbumEnrichmentService enrichment;
    @Autowired CsvService csvService;

    @DynamicPropertySource
    static void urls(DynamicPropertyRegistry registry) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            boolean mb = exchange.getRequestURI().getPath().startsWith("/mb");
            if (mb) lastQuery = exchange.getRequestURI().getQuery();
            byte[] body = (mb ? musicBrainz : itunes).getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(mb ? musicBrainzStatus : itunesStatus, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        registry.add("enrichment.musicbrainz-url", () -> base + "/mb");
        registry.add("enrichment.itunes-url", () -> base + "/itunes");
    }

    @AfterAll
    static void stop() {
        server.stop(0);
    }

    @BeforeEach
    void reset() {
        albums.deleteAll();
        musicBrainz = "{\"release-groups\":[]}";
        itunes = "{\"results\":[]}";
        musicBrainzStatus = 200;
        itunesStatus = 200;
        enrichment.retryMissing();
    }

    private Long add(String title, String artist, String cover, String release) {
        return albumService.saveAlbumFromDto(new AlbumRequestDto(title, artist, null, 8.0, cover, null, null, release)).id();
    }

    private Album find(Long id) {
        return albums.findById(id).orElseThrow();
    }

    @Test
    void usesTheOriginalAlbumDateFromMusicBrainz() throws Exception {
        musicBrainz = """
                {"release-groups":[
                  {"title":"Disco Finto","first-release-date":"1975","primary-type":"Single","artist-credit":[{"name":"Gruppo Finto"}]},
                  {"title":"Disco Finto","first-release-date":"1977","primary-type":"Album","artist-credit":[{"name":"Gruppo Finto"}]},
                  {"title":"Disco Finto","first-release-date":"1977-09-23","primary-type":"Album","artist-credit":[{"name":"The Gruppo Finto"}]},
                  {"title":"Disco Finto","first-release-date":"1960","primary-type":"Album","artist-credit":[{"name":"Altri"}]}]}
                """;
        Long id = add("Disco Finto (Deluxe Edition)", "Gruppo Finto (Altro Progetto)", null, null);
        enrichment.enrichPending();

        assertThat(find(id).getReleaseDate()).isEqualTo("1977-09-23");
        assertThat(find(id).getReleaseSource()).isEqualTo(ReleaseSource.MUSICBRAINZ);
        assertThat(lastQuery).contains("\"Disco Finto\"").doesNotContain("Deluxe");
    }

    @Test
    void fallsBackToItunesAndRechecksLaterIfMusicBrainzWasDown() throws Exception {
        musicBrainzStatus = 503;
        itunes = """
                {"results":[{"collectionName":"Disco Finto (Remastered)","artistName":"Gruppo Finto","releaseDate":"1973-01-01T08:00:00Z"}]}
                """;
        Long id = add("Disco Finto", "Gruppo Finto", null, null);
        enrichment.enrichPending();

        // Il primo gennaio di iTunes è un segnaposto: resta solo l'anno.
        assertThat(find(id).getReleaseDate()).isEqualTo("1973");
        assertThat(find(id).getReleaseSource()).isEqualTo(ReleaseSource.ITUNES_TEMPORARY);
    }

    @Test
    void newAlbumsComeBeforeTheRecheckOfTemporaryDates() throws Exception {
        for (int i = 0; i < 3; i++) {
            Album album = find(add("Disco " + i, "Gruppo", null, null));
            album.setRelease("1973", ReleaseSource.ITUNES_TEMPORARY);
            albums.save(album);
        }
        ReflectionTestUtils.setField(enrichment, "lastRecheck", Instant.EPOCH);
        // Un album arriva mentre il ricontrollo è in corso.
        AtomicReference<Long> added = new AtomicReference<>();
        doAnswer(call -> {
            if (added.get() == null) added.set(add("Appena aggiunto", "Gruppo", null, null));
            return null;
        }).when(sleeper).sleep(any());
        enrichment.enrichPending();
        assertThat(albums.findIdsByReleaseSource(ReleaseSource.ITUNES_TEMPORARY)).hasSizeGreaterThanOrEqualTo(2);

        enrichment.enrichPending();
        assertThat(find(added.get()).getReleaseSource()).isEqualTo(ReleaseSource.NOT_FOUND);
        enrichment.enrichPending();
        assertThat(albums.findIdsByReleaseSource(ReleaseSource.ITUNES_TEMPORARY)).isEmpty();
    }

    @Test
    void offlineLeavesAlbumsPending() throws Exception {
        musicBrainzStatus = 503;
        itunesStatus = 503;
        for (int i = 0; i < 4; i++) add("Disco " + i, "Gruppo", null, null);
        enrichment.enrichPending();

        assertThat(enrichment.status().releasePending()).isEqualTo(4);
        assertThat(enrichment.status().offline()).isTrue();
    }

    @Test
    void withMusicBrainzDownUnknownAlbumsWaitInsteadOfBeingMarkedNotFound() throws Exception {
        musicBrainzStatus = 503;
        for (int i = 0; i < 5; i++) add("Disco " + i, "Gruppo", null, null);
        enrichment.enrichPending();

        assertThat(enrichment.status().releasePending()).isEqualTo(5);
        assertThat(enrichment.status().offline()).isFalse();
    }

    @Test
    void notFoundIsNotSearchedAgainUntilRequested() throws Exception {
        Long id = add("Introvabile", "Nessuno", null, null);
        enrichment.enrichPending();
        assertThat(find(id).getReleaseSource()).isEqualTo(ReleaseSource.NOT_FOUND);
        assertThat(enrichment.status().releasePending()).isZero();

        enrichment.retryMissing();
        assertThat(enrichment.status().releasePending()).isEqualTo(1);
    }

    @Test
    void manualDatesAreKeptAndRenamingSearchesAgain() throws Exception {
        Long manual = add("Disco Finto", "Gruppo Finto", null, "03/1980");
        Long automatic = add("Altro", "Gruppo Finto", null, null);
        albums.saveRelease(automatic, "Altro", "Gruppo Finto", null, "1990", ReleaseSource.ITUNES);
        enrichment.enrichPending();
        assertThat(find(manual).getReleaseDate()).isEqualTo("1980-03");

        // Il modulo rimanda la data già presente: non deve diventare manuale.
        albumService.updateAlbum(automatic, new AlbumRequestDto("Altro", "Gruppo Finto", null, 9.0, null, null, null, "1990"));
        assertThat(find(automatic).getReleaseSource()).isEqualTo(ReleaseSource.ITUNES);
        albumService.updateAlbum(automatic, new AlbumRequestDto("Nuovo titolo", "Gruppo Finto", null, 9.0, null, null, null, "1990"));
        assertThat(find(automatic).getReleaseDate()).isNull();
    }

    @Test
    void coverColorIsResetWhenTheCoverChanges() throws Exception {
        when(covers.download(anyString())).thenReturn(Optional.empty());
        Long id = add("Disco", "Gruppo", "https://example.com/a.jpg", "1980");
        enrichment.enrichPending();
        assertThat(find(id).getCoverColor()).isEqualTo("none");

        albumService.updateAlbum(id, new AlbumRequestDto("Disco", "Gruppo", null, 8.0, "https://example.com/b.jpg", null, null, "1980"));
        assertThat(find(id).getCoverColor()).isNull();
    }

    @Test
    void csvKeepsReleaseDatesAndOldFilesDoNotEraseThem() throws Exception {
        Long id = add("Disco", "Gruppo", null, "28/03/1973");
        byte[] exported = csvService.writeCsv(albumService.getAllAlbumsList()).readAllBytes();
        assertThat(new String(exported, StandardCharsets.UTF_8)).contains("28/03/1973");

        albumService.saveAlbumsBatch(csvService.parseCsv(new MockMultipartFile("file",
                "id,albumName,artistName,listenDate,mark,urlCover,genreName,ownedFormat\n1,Disco,Gruppo,,7,,,CD\n".getBytes())));
        assertThat(find(id).getReleaseDate()).isEqualTo("1973-03-28");
        assertThat(find(id).getMark()).isEqualTo(7);

        albums.deleteAll();
        albumService.saveAlbumsBatch(csvService.parseCsv(new MockMultipartFile("file", exported)));
        assertThat(albums.findAll()).extracting(Album::getReleaseDate).containsExactly("1973-03-28");
    }

    @Test
    void differentArtistsOrTitlesNeverMatch() {
        List<ReleaseCandidate> found = List.of(new ReleaseCandidate("Disco Finto", "Altro Gruppo", "1980", 0),
                new ReleaseCandidate("Disco Finto (Live)", "Gruppo Finto", "1981", 0));
        assertThat(AlbumEnrichmentService.bestDate("Disco Finto", "Gruppo Finto", found)).isEmpty();
    }
}
