package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.exception.ResourceNotFoundException;
import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.Genre;
import com.silviosanto.reviewManager.repository.AlbumRepository;
import com.silviosanto.reviewManager.repository.GenreRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GenreServiceTest {

    @Mock
    private GenreRepository genreRepository;

    @Mock
    private AlbumRepository albumRepository;

    @InjectMocks
    private GenreService genreService;

    @Test
    void testGetAllGenresReturnsAllPersistedGenres() {
        Genre g1 = new Genre("Rock", "#ef4444");
        Genre g2 = new Genre("Ambient", "#3b82f6");

        when(genreRepository.findAll()).thenReturn(List.of(g1, g2));

        List<Genre> result = genreService.getAllGenres();

        assertThat(result).hasSize(2);
        assertThat(result).extracting(Genre::getName).containsExactly("Rock", "Ambient");
        verify(genreRepository, times(1)).findAll();
    }

    @Test
    void testUpdateGenreUpdatesNameAndColor() {
        Long id = 1L;
        Genre genre = new Genre("Old Name", "#000000");
        genre.setId(id);

        when(genreRepository.findById(id)).thenReturn(Optional.of(genre));
        when(genreRepository.save(any(Genre.class))).thenAnswer(inv -> inv.getArgument(0));

        Genre updated = genreService.updateGenre(id, "Post-Rock", "#8b5cf6");

        assertThat(updated.getName()).isEqualTo("Post-Rock");
        assertThat(updated.getColor()).isEqualTo("#8b5cf6");
        verify(genreRepository, times(1)).save(genre);
    }

    @Test
    void testUpdateGenreNotFoundThrowsResourceNotFoundException() {
        when(genreRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> genreService.updateGenre(99L, "Jazz", "#10b981"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Genere non trovato con id: 99");

        verify(genreRepository, never()).save(any());
    }

    @Test
    void testDeleteGenreAltroThrowsIllegalArgumentException() {
        Genre altro = new Genre("Altro", "#64748b");
        altro.setId(1L);

        when(genreRepository.findById(1L)).thenReturn(Optional.of(altro));

        assertThatThrownBy(() -> genreService.deleteGenreWithFallback(1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Non puoi eliminare il genere di default 'Altro'");

        verify(genreRepository, never()).delete(any());
        verifyNoInteractions(albumRepository);
    }

    @Test
    void testDeleteGenreWithFallbackReassignsAlbumsToAltro() {
        Long genreId = 2L;
        Genre ambient = new Genre("Ambient", "#3b82f6");
        ambient.setId(genreId);

        Genre fallbackAltro = new Genre("Altro", "#64748b");
        fallbackAltro.setId(99L);

        Album album1 = new Album();
        album1.setGenre(ambient);

        Album album2 = new Album();
        album2.setGenre(ambient);

        Genre rock = new Genre("Rock", "#ef4444");
        rock.setId(3L);
        Album otherAlbum = new Album();
        otherAlbum.setGenre(rock);

        when(genreRepository.findById(genreId)).thenReturn(Optional.of(ambient));
        when(genreRepository.findByNameIgnoreCase("Altro")).thenReturn(Optional.of(fallbackAltro));
        when(albumRepository.findAll()).thenReturn(List.of(album1, album2, otherAlbum));

        genreService.deleteGenreWithFallback(genreId);

        assertThat(album1.getGenre().getName()).isEqualTo("Altro");
        assertThat(album2.getGenre().getName()).isEqualTo("Altro");
        assertThat(otherAlbum.getGenre().getName()).isEqualTo("Rock");

        verify(albumRepository, times(1)).saveAll(List.of(album1, album2));
        verify(genreRepository, times(1)).delete(ambient);
    }
}