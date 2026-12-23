package com.silviosanto.reviewManager.client;

import com.silviosanto.reviewManager.config.StatsFmProperties;
import com.silviosanto.reviewManager.exception.ExternalServiceException;
import com.silviosanto.reviewManager.dto.StatsFmSummaryDto;
import com.silviosanto.reviewManager.dto.StatsFmSummaryDto.RecentTrack;
import com.silviosanto.reviewManager.dto.StatsFmSummaryDto.TopItem;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/** Ascolti da stats.fm. L'API è pubblica ma non documentata: può cambiare senza preavviso. */
@Component
public class StatsFmClient {

    private static final int PAGE_SIZE = 500;
    private static final int MAX_PAGES = 100;
    private static final int TOP_SIZE = 10;
    /** Di album ne servono di più: l'interfaccia ci cerca quelli non ancora recensiti. */
    private static final int TOP_ALBUMS_SIZE = 100;

    private record TopAlbumsPage(List<TopAlbum> items) {
    }

    private record TopAlbum(int streams, AlbumItem album) {
    }

    private record StatsBody(StatsItem items) {
    }

    private record StatsItem(int count, long durationMs, Cardinality cardinality) {
    }

    private record Cardinality(int tracks, int artists, int albums) {
    }

    private record TopArtistsPage(List<TopArtist> items) {
    }

    private record TopArtist(int streams, Artist artist) {
    }

    private record AlbumItem(long id, String name, List<Artist> artists, ExternalIds externalIds) {
    }

    private record Artist(String name) {
    }

    private record TopTracksPage(List<TopTrack> items) {
    }

    private record TopTrack(int streams, Track track) {
    }

    private record Track(String name, List<Artist> artists, List<AlbumName> albums) {
    }

    private record AlbumName(String name) {
    }

    private record TopGenresPage(List<TopGenre> items) {
    }

    private record TopGenre(int streams, Tag genre) {
    }

    private record Tag(String tag) {
    }

    private record DatesBody(Dates items) {
    }

    private record Dates(Map<Integer, Slot> hours, Map<Integer, Slot> weekDays, Map<Integer, Slot> months, Map<Integer, Slot> years) {
    }

    private record Slot(int count) {
    }

    private record RecentPage(List<RecentStream> items) {
    }

    private record RecentStream(Instant endTime, Track track) {
    }

    private record ExternalIds(List<String> spotify) {
    }

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final StatsFmProperties properties;

    public StatsFmClient(RestClient restClient, ObjectMapper objectMapper, StatsFmProperties properties) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    public List<ListenedAlbum> fetchListenedAlbums() {
        Map<Long, ListenedAlbum> albums = new LinkedHashMap<>();
        int offset = 0;
        for (int i = 0; i < MAX_PAGES; i++) {
            List<TopAlbum> items = fetchTopAlbums("lifetime", PAGE_SIZE, offset);
            // Ci si ferma solo su una pagina vuota: il server può restituirne meno di quanti richiesti.
            if (items.isEmpty()) return new ArrayList<>(albums.values());
            for (TopAlbum top : items) {
                if (top.album() != null && top.album().name() != null) {
                    albums.put(top.album().id(), toListenedAlbum(top));
                }
            }
            offset += items.size();
        }
        throw unavailable(null);
    }

    public StatsFmSummaryDto fetchSummary(String range) {
        StatsItem stats = get("/streams/stats?range={range}", StatsBody.class, range).items();
        List<TopArtist> artists = get("/top/artists?range={range}&limit={limit}", TopArtistsPage.class, range, TOP_SIZE).items();
        List<TopTrack> tracks = get("/top/tracks?range={range}&limit={limit}", TopTracksPage.class, range, TOP_SIZE).items();
        List<TopGenre> genres = get("/top/genres?range={range}&limit={limit}", TopGenresPage.class, range, TOP_SIZE).items();
        Dates dates = get("/streams/stats/dates?range={range}&timeZone={zone}", DatesBody.class, range, properties.timeZone()).items();
        List<RecentStream> recent = get("/streams/recent?limit={limit}", RecentPage.class, TOP_SIZE).items();
        if (stats == null || stats.cardinality() == null || artists == null || tracks == null
                || genres == null || dates == null || recent == null) throw unavailable(null);

        return new StatsFmSummaryDto(
                stats.count(), Duration.ofMillis(stats.durationMs()).toHours(),
                stats.cardinality().tracks(), stats.cardinality().artists(), stats.cardinality().albums(),
                artists.stream().map(top -> new TopItem(top.artist().name(), null, top.streams())).toList(),
                fetchTopAlbums(range, TOP_ALBUMS_SIZE, 0).stream().map(this::toListenedAlbum)
                        .map(album -> new TopItem(album.name(), album.primaryArtist(), album.streams())).toList(),
                tracks.stream().map(top -> new TopItem(top.track().name(), firstArtist(top.track()), top.streams())).toList(),
                genres.stream().filter(top -> top.genre() != null).limit(TOP_SIZE)
                        .map(top -> new TopItem(top.genre().tag(), null, top.streams())).toList(),
                counts(dates.hours()), counts(dates.weekDays()), counts(dates.months()), counts(dates.years()),
                recent.stream().limit(TOP_SIZE).map(stream -> new RecentTrack(stream.track().name(), firstArtist(stream.track()),
                        stream.track().albums() == null || stream.track().albums().isEmpty()
                                ? null : stream.track().albums().getFirst().name(), stream.endTime())).toList());
    }

    private static String firstArtist(Track track) {
        return track.artists() == null || track.artists().isEmpty() ? "" : track.artists().getFirst().name();
    }

    private static Map<Integer, Integer> counts(Map<Integer, Slot> slots) {
        Map<Integer, Integer> counts = new TreeMap<>();
        if (slots != null) slots.forEach((key, slot) -> counts.put(key, slot.count()));
        return counts;
    }

    private List<TopAlbum> fetchTopAlbums(String range, int limit, int offset) {
        List<TopAlbum> items = get("/top/albums?range={range}&limit={limit}&offset={offset}",
                TopAlbumsPage.class, range, limit, offset).items();
        if (items == null) throw unavailable(null);
        return items;
    }

    private <T> T get(String path, Class<T> type, Object... variables) {
        if (properties.user() == null || properties.user().isBlank()) {
            throw new ExternalServiceException(HttpStatus.CONFLICT, "STATSFM_USER non è configurato.");
        }
        Object[] all = Stream.concat(Stream.of(properties.user()), Stream.of(variables)).toArray();
        try {
            ResponseEntity<byte[]> response = restClient.get()
                    .uri(properties.apiUrl() + "/users/{user}" + path, all)
                    .retrieve()
                    .toEntity(byte[].class);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                T body = objectMapper.readValue(response.getBody(), type);
                if (body != null) return body;
            }
        } catch (RestClientException | JacksonException e) {
            throw unavailable(e);
        }
        throw unavailable(null);
    }

    private ListenedAlbum toListenedAlbum(TopAlbum top) {
        AlbumItem album = top.album();
        String artist = album.artists() == null || album.artists().isEmpty() ? "" : album.artists().getFirst().name();
        List<String> ids = album.externalIds() == null || album.externalIds().spotify() == null
                ? List.of() : album.externalIds().spotify();
        return new ListenedAlbum(album.id(), album.name(), artist, ids, top.streams());
    }

    private ExternalServiceException unavailable(Throwable cause) {
        return new ExternalServiceException(HttpStatus.BAD_GATEWAY, "stats.fm non risponde correttamente.", cause);
    }
}
