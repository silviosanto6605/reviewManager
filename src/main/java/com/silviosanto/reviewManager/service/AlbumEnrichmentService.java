package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.client.CoverClient;
import com.silviosanto.reviewManager.client.ReleaseCandidate;
import com.silviosanto.reviewManager.client.ReleaseCatalogClient;
import com.silviosanto.reviewManager.dto.EnrichmentStatusDto;
import com.silviosanto.reviewManager.exception.ExternalServiceException;
import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.ReleaseSource;
import com.silviosanto.reviewManager.repository.AlbumRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Completa gli album con la data di uscita originale e il colore della copertina. Lavora in sottofondo
 * e a piccoli passi: ogni album viene salvato subito, quindi si può spegnere l'app in qualsiasi momento.
 */
@Service
public class AlbumEnrichmentService {

    static final String NO_COLOR = "none";
    private static final int MAX_CONSECUTIVE_FAILURES = 3;
    /** MusicBrainz è spesso sovraccarico: dopo qualche errore di fila si usa solo iTunes per un po'. */
    private static final Duration MUSICBRAINZ_PAUSE = Duration.ofMinutes(5);
    private static final Duration PAUSE_WHEN_OFFLINE = Duration.ofMinutes(10);
    private static final Duration RECHECK_TEMPORARY_EVERY = Duration.ofHours(6);
    private static final Duration RETRY_COVER_AFTER = Duration.ofHours(12);

    private record Release(String date, ReleaseSource source) {
    }

    private final AlbumRepository albums;
    private final ReleaseCatalogClient catalog;
    private final CoverClient covers;
    private final boolean enabled;
    private final Clock clock = Clock.systemUTC();

    private final Map<Long, Instant> coverRetryAt = new ConcurrentHashMap<>();
    private volatile Instant pausedUntil = Instant.EPOCH;
    private Instant lastRecheck = Instant.EPOCH;
    private Instant musicBrainzRetryAt = Instant.EPOCH;
    private int musicBrainzFailures;

    public AlbumEnrichmentService(AlbumRepository albums, ReleaseCatalogClient catalog, CoverClient covers,
                                  @Value("${enrichment.enabled:true}") boolean enabled) {
        this.albums = albums;
        this.catalog = catalog;
        this.covers = covers;
        this.enabled = enabled;
    }

    /** Un solo giro alla volta: con due la frequenza delle richieste supererebbe i limiti dei cataloghi. */
    public synchronized void enrichPending() throws InterruptedException {
        if (clock.instant().isBefore(pausedUntil)) return;

        for (Long id : albums.findIdsWithoutCoverColor()) findColor(id);

        List<Long> pending = albums.findIdsWithoutRelease();
        boolean recheck = pending.isEmpty() && lastRecheck.plus(RECHECK_TEMPORARY_EVERY).isBefore(clock.instant());
        if (recheck) {
            lastRecheck = clock.instant();
            pending = albums.findIdsByReleaseSource(ReleaseSource.ITUNES_TEMPORARY);
        }

        int failures = 0;
        for (Long id : pending) {
            // Ricontrollare senza MusicBrainz non servirebbe, e un album nuovo ha la precedenza:
            // il resto si riprende al giro successivo.
            if (recheck && (musicBrainzPaused() || !albums.findIdsWithoutRelease().isEmpty())) {
                lastRecheck = Instant.EPOCH;
                return;
            }
            try {
                findRelease(id);
                failures = 0;
            } catch (ExternalServiceException e) {
                if (++failures == MAX_CONSECUTIVE_FAILURES) {
                    pausedUntil = clock.instant().plus(PAUSE_WHEN_OFFLINE);
                    return;
                }
            }
        }
    }

    public EnrichmentStatusDto status() {
        return new EnrichmentStatusDto(albums.count(), albums.countByReleaseDateNotNull(),
                albums.countByReleaseSource(ReleaseSource.NOT_FOUND), albums.findIdsWithoutRelease().size(),
                albums.findIdsWithoutCoverColor().size(), enabled, clock.instant().isBefore(pausedUntil));
    }

    /** Rimette in coda ciò che non è stato trovato. */
    public void retryMissing() {
        albums.forgetReleasesNotFound();
        albums.forgetMissingColors(NO_COLOR);
        coverRetryAt.clear();
        pausedUntil = Instant.EPOCH;
        musicBrainzRetryAt = Instant.EPOCH;
        musicBrainzFailures = 0;
    }

    private boolean musicBrainzPaused() {
        return clock.instant().isBefore(musicBrainzRetryAt);
    }

    private void findRelease(Long id) throws InterruptedException {
        Album album = albums.findById(id).orElse(null);
        if (album == null || album.getReleaseSource() == ReleaseSource.MANUAL) return;

        // "Polygon Window (Aphex Twin)": la nota tra parentesi non fa parte del nome.
        String artist = album.getArtistName().replaceAll("\\s*\\([^)]*\\)", "").trim();
        Release release = lookUp(album.getAlbumName(), artist.isEmpty() ? album.getArtistName() : artist);
        if (release == null) return;
        // La modifica vale solo se nel frattempo l'utente non ha cambiato l'album.
        albums.saveRelease(id, album.getAlbumName(), album.getArtistName(), album.getReleaseSource(),
                release.date(), release.source());
    }

    private Release lookUp(String title, String artist) throws InterruptedException {
        boolean musicBrainzDown = musicBrainzPaused();
        if (!musicBrainzDown) {
            try {
                Optional<String> date = bestDate(title, artist, catalog.searchMusicBrainz(title, artist));
                musicBrainzFailures = 0;
                if (date.isPresent()) return new Release(date.get(), ReleaseSource.MUSICBRAINZ);
            } catch (ExternalServiceException e) {
                musicBrainzDown = true;
                if (++musicBrainzFailures >= MAX_CONSECUTIVE_FAILURES) musicBrainzRetryAt = clock.instant().plus(MUSICBRAINZ_PAUSE);
            }
        }
        Optional<String> date = bestDate(title, artist, catalog.searchItunes(title, artist));
        if (date.isPresent()) {
            return new Release(date.get(), musicBrainzDown ? ReleaseSource.ITUNES_TEMPORARY : ReleaseSource.ITUNES);
        }
        // "Non trovato" solo se hanno risposto entrambi: altrimenti l'album resta in attesa.
        return musicBrainzDown ? null : new Release(null, ReleaseSource.NOT_FOUND);
    }

    /** Stesso titolo e stesso artista; tra le corrispondenze vince l'album vero e proprio, poi la data più vecchia. */
    static Optional<String> bestDate(String title, String artist, List<ReleaseCandidate> candidates) {
        String titleKey = AlbumTitleNormalizer.titleKey(title);
        Set<String> artistWords = words(artist);
        return candidates.stream()
                .filter(c -> AlbumTitleNormalizer.titleKey(c.title()).equals(titleKey))
                .filter(c -> {
                    Set<String> found = words(c.artist());
                    return found.containsAll(artistWords) || artistWords.containsAll(found);
                })
                .filter(c -> c.date().matches("\\d{4}(-\\d{2}){0,2}"))
                .min(Comparator.comparingInt(ReleaseCandidate::rank)
                        // "1977" e "1977-09-23" sono lo stesso anno: si preferisce la data più precisa.
                        .thenComparing(c -> c.date().substring(0, 4))
                        .thenComparing(c -> -c.date().length())
                        .thenComparing(ReleaseCandidate::date))
                .map(ReleaseCandidate::date);
    }

    private static Set<String> words(String artist) {
        return Set.copyOf(Arrays.asList(AlbumTitleNormalizer.artistKey(artist).split(" ")));
    }

    private void findColor(Long id) throws InterruptedException {
        if (coverRetryAt.getOrDefault(id, Instant.EPOCH).isAfter(clock.instant())) return;
        String url = albums.findById(id).map(Album::getUrlCover).orElse(null);
        if (url == null) return;
        try {
            String color = covers.download(url).flatMap(CoverImages::color).orElse(NO_COLOR);
            albums.saveCoverColor(id, url, color);
        } catch (IOException e) {
            coverRetryAt.put(id, clock.instant().plus(RETRY_COVER_AFTER)); // sito irraggiungibile, o niente rete
        }
    }
}
