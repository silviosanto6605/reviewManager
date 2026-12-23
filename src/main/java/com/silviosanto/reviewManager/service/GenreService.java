package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.dto.GenreCsvRow;
import com.silviosanto.reviewManager.exception.ResourceNotFoundException;
import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.Genre;
import com.silviosanto.reviewManager.repository.AlbumRepository;
import com.silviosanto.reviewManager.repository.GenreRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class GenreService {

    private final GenreRepository genreRepository;
    private final AlbumRepository albumRepository;

    public GenreService(GenreRepository genreRepository, AlbumRepository albumRepository) {
        this.genreRepository = genreRepository;
        this.albumRepository = albumRepository;
    }

    public List<Genre> getAllGenres() {
        return genreRepository.findAll();
    }

    /** Aggiorna il colore dei generi già presenti e crea i mancanti. Non elimina nulla. */
    @Transactional
    public List<Genre> importGenres(List<GenreCsvRow> rows) {
        List<Genre> imported = new ArrayList<>();
        for (GenreCsvRow row : rows) {
            Genre genre = genreRepository.findByNameIgnoreCase(row.name())
                    .orElseGet(() -> new Genre(row.name(), row.color()));
            genre.setColor(row.color());
            imported.add(genreRepository.save(genre));
        }
        return imported;
    }

    @Transactional
    public Genre updateGenre(Long id, String newName, String newColor) {
        Genre genre = genreRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Genere non trovato con id: " + id));

        if (newName != null && !newName.isBlank()) {
            genre.setName(newName.trim());
        }
        if (newColor != null && !newColor.isBlank()) {
            genre.setColor(newColor.trim());
        }

        return genreRepository.save(genre);
    }

    @Transactional
    public void deleteGenreWithFallback(Long id) {
        Genre genreToDelete = genreRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Genere non trovato con id: " + id));

        if ("Altro".equalsIgnoreCase(genreToDelete.getName().trim())) {
            throw new IllegalArgumentException("Non puoi eliminare il genere di default 'Altro'");
        }

        Genre fallbackGenre = genreRepository.findByNameIgnoreCase("Altro")
                .orElseGet(() -> {
                    Genre altro = new Genre("Altro", "#64748b");
                    return genreRepository.save(altro);
                });

        // Usa direttamente il findAll() in memoria o una query. Qui in memoria va bene per moli piccole.
        List<Album> associatedAlbums = albumRepository.findAll().stream()
                .filter(a -> a.getGenre() != null && a.getGenre().getId().equals(id))
                .toList();

        for (Album album : associatedAlbums) {
            album.setGenre(fallbackGenre);
        }
        albumRepository.saveAll(associatedAlbums);

        genreRepository.delete(genreToDelete);
    }
}