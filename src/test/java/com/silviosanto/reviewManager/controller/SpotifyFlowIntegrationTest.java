package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.client.Sleeper;
import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.SpotifyConnection;
import com.silviosanto.reviewManager.repository.AlbumRepository;
import com.silviosanto.reviewManager.repository.SpotifyAlbumRepository;
import com.silviosanto.reviewManager.repository.SpotifyConnectionRepository;
import com.silviosanto.reviewManager.service.AlbumService;
import com.silviosanto.reviewManager.service.SpotifyAuthService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Login, sync ed errori contro un server HTTP finto. Tutti gli album sono inventati. */
@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class SpotifyFlowIntegrationTest {

    private record Reply(int status, String body, Map<String, String> headers) {
        static Reply ok(String body) {
            return new Reply(200, body, Map.of());
        }
    }

    private static HttpServer server;
    /** Risposte da dare una volta sola prima di quella normale. */
    private static final Deque<Reply> spotifyQueue = new ArrayDeque<>();
    private static final Deque<Reply> tokenQueue = new ArrayDeque<>();
    private static final List<String> requests = Collections.synchronizedList(new ArrayList<>());
    private static List<String> library;
    private static int extraTotal;
    private static boolean statsFmDown;

    @Autowired MockMvc mockMvc;
    @Autowired SpotifyConnectionRepository connections;
    @Autowired SpotifyAlbumRepository spotifyAlbums;
    @Autowired AlbumRepository albums;
    @Autowired AlbumService albumService;
    @Autowired SpotifyAuthService authService;
    @MockitoBean Sleeper sleeper;

    @DynamicPropertySource
    static void urls(DynamicPropertyRegistry registry) throws IOException {
        if (server == null) {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", SpotifyFlowIntegrationTest::handle);
            server.start();
        }
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        registry.add("spotify.accounts-url", () -> base);
        registry.add("spotify.api-url", () -> base + "/v1");
        registry.add("statsfm.api-url", () -> base + "/stats");
    }

    @AfterAll
    static void stopServer() {
        server.stop(0);
        server = null;
    }

    @BeforeEach
    void resetServer() {
        spotifyQueue.clear();
        tokenQueue.clear();
        requests.clear();
        extraTotal = 0;
        statsFmDown = false;
        library = new ArrayList<>(List.of(album("a1", "Album Uno (Deluxe)", 10), album("a2", "Album Due", 10),
                album("a3", "Album Tre", 10), album("a4", "Album Quattro (Live)", 10)));
    }

    private static String album(String id, String name, int tracks) {
        return """
                {"added_at":"2026-01-02T03:04:05Z","album":{"id":"%s","name":"%s","total_tracks":%d,
                 "artists":[{"name":"Gruppo Finto"}],"images":[{"url":"https://example.com/c.jpg"}],"campo_nuovo":1}}
                """.formatted(id, name, tracks);
    }

    private static void handle(HttpExchange exchange) throws IOException {
        String uri = exchange.getRequestURI().toString();
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        requests.add(uri + " " + body);
        Reply reply;
        if (uri.equals("/api/token")) {
            reply = tokenQueue.isEmpty()
                    ? Reply.ok("{\"access_token\":\"access\",\"refresh_token\":\"refresh-segreto\",\"expires_in\":3600,\"scope\":\"user-library-read\"}")
                    : tokenQueue.poll();
        } else if (uri.startsWith("/v1/me/albums")) {
            reply = spotifyQueue.isEmpty() ? libraryPage(uri) : spotifyQueue.poll();
        } else if (uri.equals("/v1/me")) {
            reply = Reply.ok("{\"display_name\":\"Utente Finto\",\"images\":[{\"url\":\"https://example.com/a.jpg\"}]}");
        } else if (statsFmDown) {
            reply = new Reply(500, "", Map.of());
        } else if (uri.contains("/streams/stats/dates")) {
            reply = Reply.ok("{\"items\":{\"hours\":{\"22\":{\"count\":7}},\"weekDays\":{\"1\":{\"count\":5}},\"months\":{},\"years\":{\"2026\":{\"count\":120}}}}");
        } else if (uri.contains("/streams/recent")) {
            reply = Reply.ok("{\"items\":[{\"endTime\":\"2026-01-02T10:00:00.000Z\",\"track\":{\"name\":\"Brano\",\"artists\":[{\"name\":\"Gruppo Finto\"}],\"albums\":[]}}]}");
        } else if (uri.contains("/top/tracks")) {
            reply = Reply.ok("{\"items\":[{\"streams\":6,\"track\":{\"name\":\"Brano\",\"artists\":[{\"name\":\"Gruppo Finto\"}]}}]}");
        } else if (uri.contains("/top/genres")) {
            reply = Reply.ok("{\"items\":[{\"streams\":9,\"genre\":{\"tag\":\"glitch\"}}]}");
        } else if (uri.contains("/streams/stats")) {
            reply = Reply.ok("{\"items\":{\"count\":120,\"durationMs\":7200000,\"cardinality\":{\"tracks\":50,\"artists\":9,\"albums\":12}}}");
        } else if (uri.contains("/top/artists")) {
            reply = Reply.ok("{\"items\":[{\"streams\":40,\"artist\":{\"name\":\"Gruppo Finto\"}}]}");
        } else {
            reply = Reply.ok(uri.endsWith("offset=0") ? """
                    {"items":[{"streams":8,"album":{"id":1,"name":"Album Due","artists":[{"name":"Gruppo Finto"}],"externalIds":{"spotify":["a2"]}}},
                              {"streams":3,"album":{"id":2,"name":"Album Tre","artists":[{"name":"Gruppo Finto"}],"externalIds":{}}}]}
                    """ : "{\"items\":[]}");
        }
        byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
        reply.headers().forEach(exchange.getResponseHeaders()::add);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(reply.status(), bytes.length == 0 ? -1 : bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static Reply libraryPage(String uri) {
        int offset = Integer.parseInt(uri.replaceAll(".*offset=(\\d+).*", "$1"));
        int end = Math.min(offset + 50, library.size());
        String items = offset >= end ? "" : String.join(",", library.subList(offset, end));
        String next = end < library.size() ? "\"https://altro-host.example/v1\"" : "null";
        return Reply.ok("{\"items\":[%s],\"next\":%s,\"total\":%d}".formatted(items, next, library.size() + extraTotal));
    }

    private void login() {
        authService.completeLogin("codice");
    }

    private Album review(String title, Double mark) {
        Album album = new Album();
        album.setAlbumName(title);
        album.setArtistName("Gruppo Finto");
        album.setMark(mark);
        return albums.save(album);
    }

    private Set<String> savedIds() {
        return spotifyAlbums.findAll().stream().map(a -> a.getSpotifyId()).collect(Collectors.toSet());
    }

    // --- login

    @Test
    void loginRequestsOnlyReadScopeAndStoresEncryptedToken() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String location = mockMvc.perform(get("/api/spotify/login").session(session)
                        .with(r -> { r.setServerName("127.0.0.1"); r.setServerPort(8080); return r; }))
                .andExpect(status().isFound())
                .andReturn().getResponse().getRedirectedUrl();
        assertThat(location).contains("scope=user-library-read&")
                .contains("redirect_uri=http%3A%2F%2F127.0.0.1%3A8080%2Fcallback").contains("response_type=code");

        String state = location.replaceAll(".*state=", "");
        mockMvc.perform(get("/callback").session(session).param("code", "codice").param("state", state))
                .andExpect(redirectedUrl("/?spotify=connected"));

        SpotifyConnection saved = connections.findAll().getFirst();
        assertThat(saved.getEncryptedRefreshToken()).isNotBlank().doesNotContain("refresh-segreto");
        mockMvc.perform(get("/api/spotify/status")).andExpect(jsonPath("$.connected").value(true))
                .andExpect(jsonPath("$.loginUrl").value("http://127.0.0.1:8080/"))
                .andExpect(jsonPath("$.displayName").value("Utente Finto"))
                .andExpect(jsonPath("$.avatarUrl").value("https://example.com/a.jpg"));

        // Lo stesso state non si può riusare.
        mockMvc.perform(get("/callback").session(session).param("code", "codice").param("state", state))
                .andExpect(redirectedUrl("/?spotify=invalid-state"));
    }

    @Test
    void callbackRejectsWrongStateAndDenial() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SpotifyAuthController.STATE_ATTRIBUTE, "giusto");
        mockMvc.perform(get("/callback").session(session).param("code", "codice").param("state", "sbagliato"))
                .andExpect(redirectedUrl("/?spotify=invalid-state"));
        assertThat(requests).isEmpty();

        session.setAttribute(SpotifyAuthController.STATE_ATTRIBUTE, "giusto");
        mockMvc.perform(get("/callback").session(session).param("error", "access_denied").param("state", "giusto"))
                .andExpect(redirectedUrl("/?spotify=denied"));
    }

    @Test
    void loginFromAnotherHostIsStopped() throws Exception {
        mockMvc.perform(get("/api/spotify/login")
                        .with(r -> { r.setServerName("localhost"); r.setServerPort(8080); return r; }))
                .andExpect(redirectedUrl("/?spotify=wrong-host"));
    }

    // --- sync

    @Test
    void syncSplitsAlbumsIntoCategories() throws Exception {
        review("Album Uno", 9.0);
        review("Album Quattro", 7.0);
        login();
        mockMvc.perform(post("/api/listening/sync")).andExpect(status().isOk())
                .andExpect(jsonPath("$.added").value(4)).andExpect(jsonPath("$.warning").isEmpty());

        mockMvc.perform(get("/api/listening")).andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[?(@.spotifyId=='a1')].category").value("REVIEWED"))
                .andExpect(jsonPath("$[?(@.spotifyId=='a2')].category").value("LISTENED"))
                .andExpect(jsonPath("$[?(@.spotifyId=='a3')].category").value("NEVER_LISTENED"))
                .andExpect(jsonPath("$[?(@.spotifyId=='a3')].streamCount").value(3))
                .andExpect(jsonPath("$[?(@.spotifyId=='a4')].candidates[0].albumName").value("Album Quattro"));
        assertThat(albums.count()).isEqualTo(2);
    }

    @Test
    void confirmedMatchSurvivesSyncAndDeletedReviewIsReleased() throws Exception {
        Album review = review("Album Quattro", 7.0);
        login();
        mockMvc.perform(post("/api/listening/sync"));
        Long id = spotifyAlbums.findAll().stream().filter(a -> a.getSpotifyId().equals("a4")).findFirst().orElseThrow().getId();

        mockMvc.perform(put("/api/listening/" + id + "/match").contentType(MediaType.APPLICATION_JSON)
                .content("{\"albumId\":" + review.getId() + "}")).andExpect(status().isNoContent());
        mockMvc.perform(post("/api/listening/sync")).andExpect(jsonPath("$.added").value(0));
        mockMvc.perform(get("/api/listening"))
                .andExpect(jsonPath("$[?(@.spotifyId=='a4')].category").value("REVIEWED"));

        albumService.resetDatabase();
        mockMvc.perform(get("/api/listening")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.spotifyId=='a4')].category").value("NEVER_LISTENED"));
    }

    private Long savedId(String spotifyId) {
        return spotifyAlbums.findAll().stream().filter(a -> a.getSpotifyId().equals(spotifyId)).findFirst().orElseThrow().getId();
    }

    private void choose(String path, String body) throws Exception {
        mockMvc.perform(put("/api/listening/" + path).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isNoContent());
    }

    @Test
    void editionsOfTheSameAlbumShareOneCardUntilSeparated() throws Exception {
        library = new ArrayList<>(List.of(album("b1", "Album Due (Deluxe)", 14), album("b2", "Album Due", 10), album("b3", "Album Due (Live)", 10)));
        login();
        mockMvc.perform(post("/api/listening/sync"));
        mockMvc.perform(get("/api/listening")).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.spotifyId=='b2')].otherEditions[0].spotifyId").value("b1"));

        // Una scelta vale per tutte le edizioni e resta dopo un nuovo sync.
        choose(savedId("b2") + "/listened", "{\"listened\":false}");
        mockMvc.perform(put("/api/listening/" + savedId("b1") + "/separate")).andExpect(status().isNoContent());
        mockMvc.perform(post("/api/listening/sync"));
        mockMvc.perform(get("/api/listening")).andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[?(@.spotifyId=='b1')].category").value("NEVER_LISTENED"))
                .andExpect(jsonPath("$[?(@.spotifyId=='b2')].category").value("NEVER_LISTENED"));

        mockMvc.perform(delete("/api/listening/" + savedId("b2") + "/separate")).andExpect(status().isNoContent());
        choose(savedId("b2") + "/listened", "{\"listened\":null}");
        mockMvc.perform(get("/api/listening")).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.spotifyId=='b2')].category").value("LISTENED"));
    }

    @Test
    void wrongAutomaticMatchCanBeRejectedAndLinkedByHand() throws Exception {
        Album wrong = review("Album Uno", 9.0);
        login();
        mockMvc.perform(post("/api/listening/sync"));
        Long id = savedId("a1");
        choose(id + "/match", "{\"albumId\":null}");
        mockMvc.perform(post("/api/listening/sync"));
        mockMvc.perform(get("/api/listening"))
                .andExpect(jsonPath("$[?(@.spotifyId=='a1')].category").value("NEVER_LISTENED"))
                .andExpect(jsonPath("$[?(@.spotifyId=='a1')].candidates[*]").isEmpty());

        // Una recensione aggiunta dopo si abbina ancora da sola; una qualsiasi si collega a mano.
        Album right = review("Album Uno", 6.0);
        mockMvc.perform(get("/api/listening")).andExpect(jsonPath("$[?(@.spotifyId=='a1')].review.id").value(right.getId().intValue()));
        choose(id + "/match", "{\"albumId\":" + wrong.getId() + "}");
        mockMvc.perform(get("/api/listening")).andExpect(jsonPath("$[?(@.spotifyId=='a1')].review.id").value(wrong.getId().intValue()));

        mockMvc.perform(delete("/api/spotify/connection"));
        assertThat(spotifyAlbums.count()).isZero();
        assertThat(albums.count()).isEqualTo(2);
    }

    @Test
    void readsEveryPageAndRemovesUnsavedAlbums() throws Exception {
        login();
        library = IntStream.range(0, 120).mapToObj(i -> album("p" + i, "Titolo " + i, 10)).collect(Collectors.toList());
        mockMvc.perform(post("/api/listening/sync")).andExpect(jsonPath("$.saved").value(120));
        library.remove(0);
        mockMvc.perform(post("/api/listening/sync")).andExpect(jsonPath("$.removed").value(1));
        assertThat(savedIds()).hasSize(119).doesNotContain("p0");
    }

    @Test
    void incompleteLibraryRemovesNothing() throws Exception {
        login();
        mockMvc.perform(post("/api/listening/sync"));
        library.remove(0);
        extraTotal = 1;
        mockMvc.perform(post("/api/listening/sync")).andExpect(jsonPath("$.removed").value(0))
                .andExpect(jsonPath("$.warning").value(containsString("nessun album rimosso")));
        assertThat(savedIds()).contains("a1");
    }

    @Test
    void statsFmFailureKeepsPreviousCounts() throws Exception {
        login();
        mockMvc.perform(post("/api/listening/sync"));
        statsFmDown = true;
        library.add(album("a5", "Album Cinque", 10));
        mockMvc.perform(post("/api/listening/sync")).andExpect(status().isOk())
                .andExpect(jsonPath("$.warning").value(containsString("stats.fm")));
        mockMvc.perform(get("/api/listening"))
                .andExpect(jsonPath("$[?(@.spotifyId=='a2')].streamCount").value(8))
                .andExpect(jsonPath("$[?(@.spotifyId=='a5')].category").value("UNKNOWN"));
    }

    @Test
    void disconnectDeletesSpotifyDataButNotReviews() throws Exception {
        review("Album Uno", 9.0);
        login();
        mockMvc.perform(post("/api/listening/sync"));
        mockMvc.perform(delete("/api/spotify/connection")).andExpect(status().isNoContent());
        assertThat(connections.count()).isZero();
        assertThat(spotifyAlbums.count()).isZero();
        assertThat(albums.count()).isEqualTo(1);
    }

    @Test
    void statsFmSummaryIsReadOnly() throws Exception {
        mockMvc.perform(get("/api/statsfm").param("range", "weeks")).andExpect(status().isOk())
                .andExpect(jsonPath("$.streams").value(120)).andExpect(jsonPath("$.hours").value(2))
                .andExpect(jsonPath("$.topArtists[0].name").value("Gruppo Finto"))
                .andExpect(jsonPath("$.topTracks[0].detail").value("Gruppo Finto"))
                .andExpect(jsonPath("$.topGenres[0].name").value("glitch"))
                .andExpect(jsonPath("$.byHour.22").value(7)).andExpect(jsonPath("$.byWeekday.1").value(5))
                .andExpect(jsonPath("$.recent[0].name").value("Brano"))
                .andExpect(jsonPath("$.topAlbums[0].detail").value("Gruppo Finto"));
        mockMvc.perform(get("/api/statsfm").param("range", "altro")).andExpect(status().isBadRequest());
        statsFmDown = true;
        mockMvc.perform(get("/api/statsfm")).andExpect(status().isBadGateway());
    }

    // --- errori

    @Test
    void shortRateLimitIsRetriedAfterTheRequestedWait() throws Exception {
        login();
        spotifyQueue.add(new Reply(429, "{\"error\":{\"status\":429}}", Map.of("Retry-After", "7")));
        mockMvc.perform(post("/api/listening/sync")).andExpect(status().isOk());
        verify(sleeper).sleep(Duration.ofSeconds(7));
    }

    @Test
    void rateLimitStopsAfterThreeRetries() throws Exception {
        login();
        for (int i = 0; i < 4; i++) spotifyQueue.add(new Reply(429, "", Map.of("Retry-After", "1")));
        mockMvc.perform(post("/api/listening/sync")).andExpect(status().isTooManyRequests());
        verify(sleeper, times(3)).sleep(any());
        assertThat(spotifyAlbums.count()).isZero();
    }

    @Test
    void quotaExceededStopsAndBlocksFurtherCalls() throws Exception {
        login();
        spotifyQueue.add(new Reply(429, "{\"error\":{\"status\":429,\"reason\":\"QUOTA_EXCEEDED\"}}", Map.of("Retry-After", "600")));
        mockMvc.perform(post("/api/listening/sync")).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value(containsString("10 minuti")));
        int calls = requests.size();
        mockMvc.perform(post("/api/listening/sync")).andExpect(status().isTooManyRequests());
        assertThat(requests).hasSize(calls);
        verify(sleeper, never()).sleep(any());
    }

    @Test
    void forbiddenIsExplainedAndNotRetried() throws Exception {
        login();
        spotifyQueue.add(new Reply(403, "", Map.of()));
        mockMvc.perform(post("/api/listening/sync")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(containsString("Premium")));
        assertThat(requests.stream().filter(r -> r.startsWith("/v1/me/albums"))).hasSize(1);
    }

    @Test
    void expiredAccessTokenIsRenewedOnce() throws Exception {
        login();
        spotifyQueue.add(new Reply(401, "", Map.of()));
        mockMvc.perform(post("/api/listening/sync")).andExpect(status().isOk());
        assertThat(requests.stream().filter(r -> r.contains("grant_type=refresh_token"))).hasSize(1);
    }

    @Test
    void revokedRefreshTokenAsksToReconnectAndKeepsAlbums() throws Exception {
        login();
        mockMvc.perform(post("/api/listening/sync"));
        authService.forgetAccessToken();
        tokenQueue.add(new Reply(400, "{\"error\":\"invalid_grant\"}", Map.of()));
        mockMvc.perform(post("/api/listening/sync")).andExpect(status().isConflict());
        mockMvc.perform(get("/api/spotify/status")).andExpect(jsonPath("$.connected").value(false));
        assertThat(spotifyAlbums.count()).isEqualTo(4);
    }

    @Test
    void temporaryTokenFailureKeepsTheConnection() throws Exception {
        login();
        authService.forgetAccessToken();
        tokenQueue.add(new Reply(503, "", Map.of()));
        mockMvc.perform(post("/api/listening/sync")).andExpect(status().isBadGateway());
        mockMvc.perform(get("/api/spotify/status")).andExpect(jsonPath("$.connected").value(true));
    }
}
