package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.dto.AlbumRequestDto;
import com.silviosanto.reviewManager.dto.AlbumResponseDto;
import com.silviosanto.reviewManager.exception.ResourceNotFoundException;
import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.Genre;
import com.silviosanto.reviewManager.repository.AlbumRepository;
import com.silviosanto.reviewManager.repository.GenreRepository;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class AlbumService {

    private final AlbumRepository albumRepository;
    private final GenreRepository genreRepository;


    public AlbumService(AlbumRepository albumRepository, GenreRepository genreRepository) {
        this.albumRepository = albumRepository;
        this.genreRepository = genreRepository;
    }

    public Page<AlbumResponseDto> getAllAlbums(String genre, Double minMark, String search, Pageable pageable) {
        String cleanGenre = (genre != null && !genre.isBlank()) ? genre.trim() : null;
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : null;

        return albumRepository.findByFilters(cleanGenre, minMark, cleanSearch, pageable)
                .map(AlbumResponseDto::fromEntity);
    }
    public AlbumResponseDto getAlbumById(Long id) {
        return albumRepository.findById(id)
                .map(AlbumResponseDto::fromEntity)
                .orElseThrow(() -> new ResourceNotFoundException("Album non trovato con id: " + id));
    }

    public void deleteAlbum(Long id) {
        if (!albumRepository.existsById(id)) {
            throw new ResourceNotFoundException("Impossibile eliminare: album non trovato con id: " + id);
        }
        albumRepository.deleteById(id);
    }

    public AlbumResponseDto saveAlbumFromDto(@Valid AlbumRequestDto dto) {
        if (dto == null) {
            throw new IllegalArgumentException("DTO cannot be null");
        }

        Genre genre = resolveGenre(dto.genreName());
        Album album = dto.toEntity(genre);
        Album savedAlbum = albumRepository.save(album);
        return AlbumResponseDto.fromEntity(savedAlbum);
    }

    public AlbumResponseDto updateAlbum(Long id, @Valid AlbumRequestDto dto) {
        if (dto == null) {
            throw new IllegalArgumentException("DTO cannot be null");
        }

        Album album = albumRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Album non trovato con id: " + id));

        Genre genre = resolveGenre(dto.genreName());

        album.setAlbumName(dto.albumName());
        album.setArtistName(dto.artistName());
        album.setListenDate(dto.listenDate());
        album.setMark(dto.mark());
        album.setUrlCover(dto.urlCover());
        album.setGenre(genre);
        album.setOwnedFormat(dto.ownedFormat());

        Album updatedAlbum = albumRepository.save(album);
        return AlbumResponseDto.fromEntity(updatedAlbum);
    }


    @Transactional
    public List<AlbumResponseDto> saveAlbumsBatch(List<AlbumRequestDto> dtos) {
        if (dtos == null || dtos.isEmpty()) {
            return List.of();
        }

        Map<String, Genre> genreCache = new HashMap<>();

        // 1. Carica tutti gli album attuali e indicizzali per chiave normalizzata "artista:::titolo"
        Map<String, Album> existingAlbumMap = new HashMap<>();
        for (Album a : albumRepository.findAll()) {
            String key = (a.getArtistName().trim() + ":::" + a.getAlbumName().trim()).toLowerCase();
            existingAlbumMap.put(key, a);
        }

        Map<String, Album> toSaveMap = new LinkedHashMap<>();

        for (AlbumRequestDto dto : dtos) {
            if (dto == null) continue;

            String cleanAlbum = dto.albumName().trim();
            String cleanArtist = dto.artistName().trim();
            String lookupKey = (cleanArtist + ":::" + cleanAlbum).toLowerCase();

            String cleanGenre = (dto.genreName() != null) ? dto.genreName().trim() : "";
            Genre genre = genreCache.computeIfAbsent(cleanGenre, this::resolveGenre);

            // Controlla prima se esiste già nel DB, poi se è già stato incontrato nello stesso CSV
            Album album = existingAlbumMap.get(lookupKey);
            if (album == null) {
                album = toSaveMap.get(lookupKey);
            }

            if (album != null) {
                // Aggiorna l'album esistente
                album.setListenDate(dto.listenDate());
                album.setMark(dto.mark());
                album.setUrlCover(dto.urlCover());
                album.setGenre(genre);
                album.setOwnedFormat(dto.ownedFormat());
            } else {
                // Crea nuovo album e aggiungilo alla mappa locale
                album = dto.toEntity(genre);
            }

            toSaveMap.put(lookupKey, album);
        }

        // Salva la lista deduplicata
        List<Album> saved = albumRepository.saveAll(new ArrayList<>(toSaveMap.values()));

        return saved.stream()
                .map(AlbumResponseDto::fromEntity)
                .toList();
    }

    public List<AlbumResponseDto> getAllAlbumsList() {
        return albumRepository.findAll()
                .stream()
                .map(AlbumResponseDto::fromEntity)
                .toList();
    }

    @Transactional
    public void resetDatabase() {
        albumRepository.deleteAll();
        genreRepository.deleteAll();
    }

    private Genre resolveGenre(String genreName) {
        if (genreName == null || genreName.isBlank())
            throw new IllegalArgumentException("Genere non può essere nullo o vuoto!");

        return genreRepository.findByNameIgnoreCase(genreName.trim())
                .orElseGet(() -> {
                    Genre newGenre = new Genre();
                    newGenre.setName(genreName.trim());
                    newGenre.setColor("#6366f1");
                    return genreRepository.save(newGenre);
                });
    }
}