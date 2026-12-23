package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.dto.AlbumResponseDto;
import com.silviosanto.reviewManager.dto.ListeningAlbumDto;
import com.silviosanto.reviewManager.dto.ListeningCategory;
import com.silviosanto.reviewManager.dto.SpotifyEditionDto;
import com.silviosanto.reviewManager.exception.ResourceNotFoundException;
import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.SpotifyAlbum;
import com.silviosanto.reviewManager.repository.AlbumRepository;
import com.silviosanto.reviewManager.repository.SpotifyAlbumRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/** Divide gli album salvati in recensiti, ascoltati e mai sentiti. */
@Service
public class ListeningService {

    /** stats.fm conta brani, non album: "ascoltato" = ascolti pari ad almeno il 70% dei brani. */
    static final double LISTENED_THRESHOLD = 0.7;

    private final SpotifyAlbumRepository spotifyAlbumRepository;
    private final AlbumRepository albumRepository;

    public ListeningService(SpotifyAlbumRepository spotifyAlbumRepository, AlbumRepository albumRepository) {
        this.spotifyAlbumRepository = spotifyAlbumRepository;
        this.albumRepository = albumRepository;
    }

    /** Un album salvato con il suo abbinamento. */
    private record Entry(SpotifyAlbum album, AlbumMatcher.Match match) {

        /** Stessa recensione, oppure stesso artista e titolo a parte l'edizione: è lo stesso disco. */
        String workKey() {
            return match.review() != null ? "review:" + match.review().getId()
                    : AlbumTitleNormalizer.artistKey(album.getPrimaryArtist()) + ":::" + AlbumTitleNormalizer.titleKey(album.getAlbumName());
        }

        String groupKey() {
            return album.isKeptSeparate() ? "separate:" + album.getId() : workKey();
        }
    }

    @Transactional
    public List<ListeningAlbumDto> getAll() {
        return groups().stream().map(this::toDto).toList();
    }

    /** Un album per gruppo; ogni scelta vale per tutte le edizioni che l'utente vede nella stessa scheda. */
    private List<List<Entry>> groups() {
        // Abbinamento ricalcolato a ogni lettura: una recensione appena aggiunta si vede subito.
        AlbumMatcher matcher = new AlbumMatcher(albumRepository.findAll());
        Map<String, List<Entry>> groups = new LinkedHashMap<>();
        for (SpotifyAlbum album : spotifyAlbumRepository.findAll(Sort.by(Sort.Direction.DESC, "savedAt"))) {
            Entry entry = new Entry(album, matcher.match(album));
            groups.computeIfAbsent(entry.groupKey(), k -> new ArrayList<>()).add(entry);
        }
        // Rappresenta il gruppo il titolo più corto: di solito è l'edizione normale.
        groups.values().forEach(group -> group.sort(Comparator.comparingInt(e -> e.album().getAlbumName().length())));
        return List.copyOf(groups.values());
    }

    private List<Entry> groupOf(Long id) {
        return groups().stream().filter(group -> group.stream().anyMatch(e -> e.album().getId().equals(id))).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Album Spotify non trovato con id: " + id));
    }

    @Transactional
    public void decideMatch(Long id, Long reviewId) {
        List<Entry> group = groupOf(id);
        if (reviewId != null) {
            Album review = albumRepository.findById(reviewId)
                    .orElseThrow(() -> new ResourceNotFoundException("Album non trovato con id: " + reviewId));
            group.forEach(entry -> entry.album().confirmReview(review));
            return;
        }
        for (Entry entry : group) {
            Stream<Album> proposed = Stream.concat(Stream.ofNullable(entry.match().review()), entry.match().candidates().stream());
            entry.album().rejectReviews(proposed.map(Album::getId).toList());
        }
    }

    @Transactional
    public void clearDecision(Long id) {
        groupOf(id).forEach(entry -> entry.album().clearDecision());
    }

    @Transactional
    public void setListened(Long id, Boolean listened) {
        groupOf(id).forEach(entry -> entry.album().setListenedOverride(listened));
    }

    @Transactional
    public void setSeparate(Long id, boolean separate) {
        List<Entry> group = groupOf(id);
        if (!separate) {
            String work = group.getFirst().workKey();
            group = groups().stream().flatMap(List::stream).filter(entry -> entry.workKey().equals(work)).toList();
        }
        group.forEach(entry -> entry.album().setKeptSeparate(separate));
    }

    private ListeningAlbumDto toDto(List<Entry> group) {
        SpotifyAlbum album = group.getFirst().album();
        AlbumMatcher.Match match = group.getFirst().match();
        Integer streams = group.stream().map(entry -> entry.album().getStreamCount()).filter(Objects::nonNull)
                .max(Comparator.naturalOrder()).orElse(null);
        return new ListeningAlbumDto(
                album.getId(), album.getSpotifyId(), album.getAlbumName(), album.getArtistName(),
                album.getUrlCover(), album.getTotalTracks(), album.getSavedAt(), streams,
                categorize(match.review(), streams, album.getTotalTracks(), album.getListenedOverride()),
                album.getMatchDecision(),
                match.review() == null ? null : AlbumResponseDto.fromEntity(match.review()),
                match.candidates().stream().map(AlbumResponseDto::fromEntity).toList(),
                group.stream().skip(1).map(entry -> SpotifyEditionDto.fromEntity(entry.album())).toList(),
                album.isKeptSeparate(), album.getListenedOverride());
    }

    static ListeningCategory categorize(Album review, Integer streams, int totalTracks, Boolean listenedOverride) {
        if (review != null) {
            // In archivio ma senza voto: ascoltato, non ancora recensito.
            return review.getMark() != null ? ListeningCategory.REVIEWED : ListeningCategory.LISTENED;
        }
        if (listenedOverride != null) {
            return listenedOverride ? ListeningCategory.LISTENED : ListeningCategory.NEVER_LISTENED;
        }
        if (streams == null) return ListeningCategory.UNKNOWN;
        int needed = Math.max(1, (int) Math.ceil(totalTracks * LISTENED_THRESHOLD));
        return streams >= needed ? ListeningCategory.LISTENED : ListeningCategory.NEVER_LISTENED;
    }
}
