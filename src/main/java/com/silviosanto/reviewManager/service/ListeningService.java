package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.dto.AlbumResponseDto;
import com.silviosanto.reviewManager.dto.ListeningAlbumDto;
import com.silviosanto.reviewManager.dto.ListeningCategory;
import com.silviosanto.reviewManager.exception.ResourceNotFoundException;
import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.SpotifyAlbum;
import com.silviosanto.reviewManager.repository.AlbumRepository;
import com.silviosanto.reviewManager.repository.SpotifyAlbumRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;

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

    @Transactional
    public List<ListeningAlbumDto> getAll() {
        // Abbinamento ricalcolato a ogni lettura: una recensione appena aggiunta si vede subito.
        AlbumMatcher matcher = new AlbumMatcher(albumRepository.findAll());
        return spotifyAlbumRepository.findAll(Sort.by(Sort.Direction.DESC, "savedAt")).stream()
                .map(album -> toDto(album, matcher.match(album)))
                .toList();
    }

    @Transactional
    public void decideMatch(Long id, Long reviewId) {
        SpotifyAlbum album = find(id);
        if (reviewId == null) {
            album.rejectReviews();
        } else {
            album.confirmReview(albumRepository.findById(reviewId)
                    .orElseThrow(() -> new ResourceNotFoundException("Album non trovato con id: " + reviewId)));
        }
        spotifyAlbumRepository.save(album);
    }

    @Transactional
    public void clearDecision(Long id) {
        SpotifyAlbum album = find(id);
        album.clearDecision();
        spotifyAlbumRepository.save(album);
    }

    private SpotifyAlbum find(Long id) {
        return spotifyAlbumRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Album Spotify non trovato con id: " + id));
    }

    private ListeningAlbumDto toDto(SpotifyAlbum album, AlbumMatcher.Match match) {
        return new ListeningAlbumDto(
                album.getId(), album.getSpotifyId(), album.getAlbumName(), album.getArtistName(),
                album.getUrlCover(), album.getTotalTracks(), album.getSavedAt(), album.getStreamCount(),
                categorize(match.review(), album.getStreamCount(), album.getTotalTracks()),
                album.getMatchDecision(),
                match.review() == null ? null : AlbumResponseDto.fromEntity(match.review()),
                match.candidates().stream().map(AlbumResponseDto::fromEntity).toList());
    }

    static ListeningCategory categorize(Album review, Integer streams, int totalTracks) {
        if (review != null) {
            // In archivio ma senza voto: ascoltato, non ancora recensito.
            return review.getMark() != null ? ListeningCategory.REVIEWED : ListeningCategory.LISTENED;
        }
        if (streams == null) return ListeningCategory.UNKNOWN;
        int needed = Math.max(1, (int) Math.ceil(totalTracks * LISTENED_THRESHOLD));
        return streams >= needed ? ListeningCategory.LISTENED : ListeningCategory.NEVER_LISTENED;
    }
}
