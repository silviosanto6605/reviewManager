package com.silviosanto.reviewManager.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.silviosanto.reviewManager.exception.ExternalServiceException;
import com.silviosanto.reviewManager.service.AlbumTitleNormalizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Cerca le date di uscita su MusicBrainz e su iTunes. Entrambi sono gratuiti e senza chiave, ma vanno interrogati piano. */
@Component
public class ReleaseCatalogClient {

    /** MusicBrainz ammette una richiesta al secondo, iTunes circa venti al minuto. */
    private static final Duration MUSICBRAINZ_PAUSE = Duration.ofMillis(1100);
    private static final Duration ITUNES_PAUSE = Duration.ofMillis(3100);
    private static final int MUSICBRAINZ_ATTEMPTS = 4;
    private static final Set<String> OTHER_RECORDINGS = Set.of("Live", "Compilation", "Remix", "Demo", "Interview", "DJ-mix");

    private record MusicBrainzPage(@JsonProperty("release-groups") List<ReleaseGroup> groups) {
    }

    private record ReleaseGroup(
            String title,
            @JsonProperty("first-release-date") String date,
            @JsonProperty("primary-type") String type,
            @JsonProperty("secondary-types") List<String> secondaryTypes,
            @JsonProperty("artist-credit") List<Credit> credits) {
    }

    private record Credit(String name) {
    }

    private record ItunesPage(List<ItunesAlbum> results) {
    }

    private record ItunesAlbum(String collectionName, String artistName, String releaseDate) {
    }

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final Sleeper sleeper;
    private final String musicBrainzUrl;
    private final String itunesUrl;
    private final String userAgent;

    public ReleaseCatalogClient(RestClient restClient, ObjectMapper objectMapper, Sleeper sleeper,
                                @Value("${enrichment.musicbrainz-url}") String musicBrainzUrl,
                                @Value("${enrichment.itunes-url}") String itunesUrl,
                                @Value("${enrichment.contact:}") String contact) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.sleeper = sleeper;
        this.musicBrainzUrl = musicBrainzUrl;
        this.itunesUrl = itunesUrl;
        this.userAgent = "album-archive/1.0" + (contact.isBlank() ? "" : " ( " + contact.trim() + " )");
    }

    public List<ReleaseCandidate> searchMusicBrainz(String title, String artist) throws InterruptedException {
        String artistWords = Arrays.stream(AlbumTitleNormalizer.artistKey(artist).split(" "))
                .map(ReleaseCatalogClient::quote).collect(Collectors.joining(" AND "));
        String query = "releasegroup:" + quote(AlbumTitleNormalizer.withoutEdition(title)) + " AND artist:(" + artistWords + ")";

        MusicBrainzPage page = null;
        for (int attempt = 1; page == null; attempt++) {
            sleeper.sleep(MUSICBRAINZ_PAUSE);
            try {
                page = get(musicBrainzUrl + "/release-group?fmt=json&limit=25&query={query}", MusicBrainzPage.class, query);
            } catch (ExternalServiceException e) {
                // Spesso risponde 503 solo perché è sovraccarico in quel momento: riprovare di solito basta.
                if (attempt == MUSICBRAINZ_ATTEMPTS) throw e;
            }
        }
        if (page.groups() == null) return List.of();
        return page.groups().stream()
                .filter(group -> group.date() != null && !group.date().isBlank())
                .map(group -> new ReleaseCandidate(group.title(), creditNames(group), group.date(), rank(group)))
                .toList();
    }

    public List<ReleaseCandidate> searchItunes(String title, String artist) throws InterruptedException {
        sleeper.sleep(ITUNES_PAUSE);
        ItunesPage page = get(itunesUrl + "/search?entity=album&country=IT&limit=25&term={term}",
                ItunesPage.class, AlbumTitleNormalizer.withoutEdition(title) + " " + artist);
        if (page.results() == null) return List.of();
        return page.results().stream()
                .filter(album -> album.collectionName() != null && album.releaseDate() != null && album.releaseDate().length() >= 10)
                .map(album -> {
                    boolean single = album.collectionName().endsWith(" - Single");
                    String name = album.collectionName().replaceFirst(" - (Single|EP)$", "");
                    String date = album.releaseDate().substring(0, 10);
                    // Il primo gennaio è quasi sempre un segnaposto: del disco si conosce solo l'anno.
                    if (date.endsWith("-01-01")) date = date.substring(0, 4);
                    return new ReleaseCandidate(name, album.artistName(), date, single ? 3 : 0);
                })
                .toList();
    }

    private <T> T get(String url, Class<T> type, String variable) {
        try {
            ResponseEntity<byte[]> response = restClient.get().uri(url, variable)
                    .header(HttpHeaders.USER_AGENT, userAgent).retrieve().toEntity(byte[].class);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                T body = objectMapper.readValue(response.getBody(), type);
                if (body != null) return body;
            }
            throw unavailable(null);
        } catch (RestClientException | JacksonException e) {
            throw unavailable(e);
        }
    }

    private static int rank(ReleaseGroup group) {
        if (group.secondaryTypes() != null && group.secondaryTypes().stream().anyMatch(OTHER_RECORDINGS::contains)) return 2;
        if ("Album".equals(group.type())) return 0;
        return "EP".equals(group.type()) ? 1 : 3;
    }

    private static String creditNames(ReleaseGroup group) {
        return group.credits() == null ? "" : group.credits().stream()
                .map(Credit::name).filter(Objects::nonNull).collect(Collectors.joining(" "));
    }

    private static String quote(String text) {
        return '"' + text.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
    }

    private static ExternalServiceException unavailable(Throwable cause) {
        return new ExternalServiceException(HttpStatus.BAD_GATEWAY, "Il catalogo delle date di uscita non risponde.", cause);
    }
}
