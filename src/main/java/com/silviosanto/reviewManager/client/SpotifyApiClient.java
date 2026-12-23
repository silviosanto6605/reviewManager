package com.silviosanto.reviewManager.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.silviosanto.reviewManager.config.SpotifyProperties;
import com.silviosanto.reviewManager.exception.ExternalServiceException;
import com.silviosanto.reviewManager.service.SpotifyAuthService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Legge album salvati (GET /me/albums) e profilo (GET /me, che non richiede scope). */
@Component
public class SpotifyApiClient {

    static final int PAGE_SIZE = 50;
    static final int MAX_RETRIES = 3;
    static final Duration MAX_WAIT = Duration.ofSeconds(30);

    private record AlbumsPage(List<SavedAlbum> items, String next, int total) {
    }

    private record ProfileBody(@JsonProperty("display_name") String displayName, List<Image> images) {
    }

    private record SavedAlbum(@JsonProperty("added_at") Instant addedAt, AlbumItem album) {
    }

    private record AlbumItem(String id, String name, List<Artist> artists, List<Image> images,
                             @JsonProperty("total_tracks") int totalTracks) {
    }

    private record Artist(String name) {
    }

    private record Image(String url) {
    }

    // "reason" è nella guida sui limiti ma non nello schema OpenAPI: può mancare.
    private record ErrorBody(ErrorDetail error) {
    }

    private record ErrorDetail(String reason) {
    }

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final SpotifyProperties properties;
    private final SpotifyAuthService authService;
    private final Sleeper sleeper;

    /** Fino a questo momento Spotify ha chiesto di non essere più chiamato. */
    private volatile Instant blockedUntil = Instant.EPOCH;

    public SpotifyApiClient(RestClient restClient, ObjectMapper objectMapper, SpotifyProperties properties,
                            SpotifyAuthService authService, Sleeper sleeper) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.authService = authService;
        this.sleeper = sleeper;
    }

    public SpotifyLibrary fetchSavedAlbums() {
        Map<String, SpotifyLibraryAlbum> albums = new LinkedHashMap<>();
        int offset = 0;
        AlbumsPage page;
        do {
            page = fetchPage(offset);
            for (SavedAlbum saved : page.items()) {
                if (saved == null || saved.album() == null || saved.album().id() == null) continue;
                albums.put(saved.album().id(), toLibraryAlbum(saved));
            }
            offset += PAGE_SIZE;
            // Avanziamo con offset invece di seguire l'URL "next": il token va solo al nostro host.
        } while (page.next() != null && !page.items().isEmpty());

        return new SpotifyLibrary(List.copyOf(albums.values()), albums.size() == page.total());
    }

    public SpotifyProfile fetchProfile() {
        try {
            ProfileBody body = objectMapper.readValue(get("/me"), ProfileBody.class);
            String avatar = body.images() == null || body.images().isEmpty() ? null : body.images().getFirst().url();
            return new SpotifyProfile(body.displayName(), avatar);
        } catch (JacksonException e) {
            throw unavailable(e);
        }
    }

    private AlbumsPage fetchPage(int offset) {
        byte[] body = get("/me/albums?limit=" + PAGE_SIZE + "&offset=" + offset);
        try {
            AlbumsPage page = objectMapper.readValue(body, AlbumsPage.class);
            if (page != null && page.items() != null) return page;
        } catch (JacksonException e) {
            throw unavailable(e);
        }
        throw unavailable(null);
    }

    private byte[] get(String path) {
        failIfBlocked();
        int retries = 0;
        boolean tokenRenewed = false;

        while (true) {
            ResponseEntity<byte[]> response = send(path);
            int status = response.getStatusCode().value();

            if (status == 200 && response.getBody() != null) return response.getBody();

            if (status == 401 && !tokenRenewed) {
                authService.forgetAccessToken();
                tokenRenewed = true;
                continue;
            }
            if (status == 401) throw authService.reconnectRequired();

            if (status == 403) {
                throw new ExternalServiceException(HttpStatus.FORBIDDEN,
                        "Spotify ha negato l'accesso. Controlla nella Dashboard che il proprietario dell'app abbia "
                                + "Premium e che il tuo account sia tra gli utenti autorizzati, poi ricollega Spotify.");
            }
            if (status == 429) {
                Duration wait = retryAfter(response.getHeaders());
                if (isQuotaExceeded(response.getBody())) {
                    throw block(wait, "Quota Spotify esaurita.");
                }
                if (retries >= MAX_RETRIES || wait.compareTo(MAX_WAIT) > 0) {
                    throw block(wait, "Troppe richieste a Spotify.");
                }
                retries++;
                pause(wait);
                continue;
            }
            throw unavailable(null);
        }
    }

    private ResponseEntity<byte[]> send(String path) {
        String accessToken = authService.accessToken();
        try {
            return restClient.get()
                    .uri(properties.apiUrl() + path)
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .retrieve()
                    .toEntity(byte[].class);
        } catch (RestClientException e) {
            throw unavailable(e);
        }
    }

    private boolean isQuotaExceeded(byte[] body) {
        if (body == null || body.length == 0) return false;
        try {
            ErrorBody parsed = objectMapper.readValue(body, ErrorBody.class);
            return parsed != null && parsed.error() != null && "QUOTA_EXCEEDED".equals(parsed.error().reason());
        } catch (JacksonException e) {
            return false;
        }
    }

    private Duration retryAfter(HttpHeaders headers) {
        String value = headers.getFirst(HttpHeaders.RETRY_AFTER);
        try {
            return Duration.ofSeconds(Math.max(1, Long.parseLong(value.trim())));
        } catch (NumberFormatException | NullPointerException e) {
            return Duration.ofSeconds(5);
        }
    }

    private void pause(Duration wait) {
        try {
            sleeper.sleep(wait);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable(e);
        }
    }

    private ExternalServiceException block(Duration wait, String reason) {
        blockedUntil = Instant.now().plus(wait);
        return tooManyRequests(reason, wait);
    }

    private void failIfBlocked() {
        Duration left = Duration.between(Instant.now(), blockedUntil);
        if (left.isPositive()) throw tooManyRequests("Spotify ha chiesto una pausa.", left);
    }

    private ExternalServiceException tooManyRequests(String reason, Duration wait) {
        long minutes = Math.max(1, (wait.toSeconds() + 59) / 60);
        return new ExternalServiceException(HttpStatus.TOO_MANY_REQUESTS,
                reason + " Riprova tra circa " + (minutes == 1 ? "un minuto." : minutes + " minuti."));
    }

    private ExternalServiceException unavailable(Throwable cause) {
        return new ExternalServiceException(HttpStatus.BAD_GATEWAY,
                "Spotify non risponde correttamente, riprova tra poco.", cause);
    }

    private SpotifyLibraryAlbum toLibraryAlbum(SavedAlbum saved) {
        AlbumItem album = saved.album();
        List<String> artists = album.artists() == null ? List.of()
                : album.artists().stream().map(Artist::name).filter(name -> name != null && !name.isBlank()).toList();
        String cover = album.images() == null || album.images().isEmpty() ? null : album.images().getFirst().url();
        return new SpotifyLibraryAlbum(album.id(), album.name(), artists, cover, album.totalTracks(), saved.addedAt());
    }
}
