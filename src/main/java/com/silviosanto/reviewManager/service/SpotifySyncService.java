package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.client.ListenedAlbum;
import com.silviosanto.reviewManager.client.SpotifyApiClient;
import com.silviosanto.reviewManager.client.SpotifyLibrary;
import com.silviosanto.reviewManager.client.SpotifyLibraryAlbum;
import com.silviosanto.reviewManager.client.StatsFmClient;
import com.silviosanto.reviewManager.dto.SyncResultDto;
import com.silviosanto.reviewManager.exception.ExternalServiceException;
import com.silviosanto.reviewManager.model.SpotifyAlbum;
import com.silviosanto.reviewManager.repository.SpotifyAlbumRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/** Allinea spotify_albums alla libreria Spotify e agli ascolti di stats.fm. */
@Service
public class SpotifySyncService {

    private static final Logger log = LoggerFactory.getLogger(SpotifySyncService.class);

    private final SpotifyApiClient spotifyApiClient;
    private final StatsFmClient statsFmClient;
    private final SpotifyAuthService authService;
    private final SpotifyAlbumRepository spotifyAlbumRepository;
    private final TransactionTemplate transaction;
    private final ReentrantLock lock = new ReentrantLock();

    public SpotifySyncService(SpotifyApiClient spotifyApiClient, StatsFmClient statsFmClient,
                              SpotifyAuthService authService, SpotifyAlbumRepository spotifyAlbumRepository,
                              TransactionTemplate transaction) {
        this.spotifyApiClient = spotifyApiClient;
        this.statsFmClient = statsFmClient;
        this.authService = authService;
        this.spotifyAlbumRepository = spotifyAlbumRepository;
        this.transaction = transaction;
    }

    public SyncResultDto sync() {
        return exclusively(() -> {
            // Prima tutta la rete, poi una transazione breve: se Spotify fallisce, il DB non cambia.
            SpotifyLibrary library = spotifyApiClient.fetchSavedAlbums();
            refreshProfile();
            List<String> warnings = new ArrayList<>();

            List<ListenedAlbum> listened = null;
            try {
                listened = statsFmClient.fetchListenedAlbums();
            } catch (ExternalServiceException e) {
                log.warn("Ascolti non aggiornati: {}", e.getMessage());
                warnings.add(e.getMessage() + " Ascolti non aggiornati.");
            }
            if (!library.complete()) {
                warnings.add("La libreria è cambiata durante il sync: nessun album rimosso, ripeti il sync.");
            }

            ListeningCounter counter = listened == null ? null : new ListeningCounter(listened);
            String warning = warnings.isEmpty() ? null : String.join(" ", warnings);
            return transaction.execute(status -> store(library, counter, warning));
        });
    }

    /** Nome e avatar sono un abbellimento: se non arrivano, login e sync vanno avanti. */
    public void refreshProfile() {
        try {
            authService.recordProfile(spotifyApiClient.fetchProfile());
        } catch (ExternalServiceException e) {
            log.warn("Profilo Spotify non aggiornato: {}", e.getMessage());
        }
    }

    /** Scollega Spotify e cancella tutti i dati che ne derivano. Le recensioni restano. */
    public void disconnect() {
        exclusively(() -> {
            transaction.executeWithoutResult(status -> {
                spotifyAlbumRepository.deleteAllInBatch();
                authService.deleteConnection();
            });
            return null;
        });
    }

    private SyncResultDto store(SpotifyLibrary library, ListeningCounter counter, String warning) {
        Map<String, SpotifyAlbum> existing = new HashMap<>();
        for (SpotifyAlbum album : spotifyAlbumRepository.findAll()) existing.put(album.getSpotifyId(), album);

        Set<String> stillSaved = new HashSet<>();
        int added = 0;
        for (SpotifyLibraryAlbum remote : library.albums()) {
            stillSaved.add(remote.spotifyId());
            // Spotify svuota il nome degli album ritirati: teniamo l'eventuale versione già nota.
            if (remote.name() == null || remote.name().isBlank() || remote.artists().isEmpty()) continue;

            SpotifyAlbum album = existing.get(remote.spotifyId());
            if (album == null) {
                album = new SpotifyAlbum(remote.spotifyId());
                added++;
            }
            update(album, remote, counter);
            spotifyAlbumRepository.save(album);
        }

        List<SpotifyAlbum> removed = library.complete()
                ? existing.values().stream().filter(a -> !stillSaved.contains(a.getSpotifyId())).toList()
                : List.of();
        spotifyAlbumRepository.deleteAll(removed);
        authService.recordSync(Instant.now());
        return new SyncResultDto(library.albums().size(), added, removed.size(), warning);
    }

    private void update(SpotifyAlbum album, SpotifyLibraryAlbum remote, ListeningCounter counter) {
        album.setAlbumName(remote.name());
        album.setArtistName(String.join(", ", remote.artists()));
        album.setPrimaryArtist(remote.artists().getFirst());
        album.setUrlCover(remote.urlCover());
        album.setTotalTracks(remote.totalTracks());
        album.setSavedAt(remote.savedAt());
        if (counter != null) {
            album.setStreamCount(counter.countStreams(remote.spotifyId(), remote.name(), remote.artists().getFirst()));
        }
    }

    private <T> T exclusively(Supplier<T> action) {
        if (!lock.tryLock()) {
            throw new ExternalServiceException(HttpStatus.CONFLICT, "C'è già un sync in corso, attendi che finisca.");
        }
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }
}
