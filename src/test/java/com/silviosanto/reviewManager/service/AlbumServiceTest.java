package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.Genre;
import com.silviosanto.reviewManager.repository.AlbumRepository;
import com.silviosanto.reviewManager.repository.GenreRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AlbumServiceTest {

    @Mock
    private AlbumRepository albumRepository;

    @Mock
    private GenreRepository genreRepository;

    @InjectMocks
    private AlbumService albumService;


    @Test
    public void testSaveAlbumWithNewGenre(){
        Genre newGenre = new Genre();
        newGenre.setName("Elettronica/Ambient");

        Album albumInput = new Album();
        albumInput.setAlbumName("Untrue");
        albumInput.setArtistName("Burial");
        albumInput.setGenre(newGenre);

        Genre savedGenre = new Genre();
        savedGenre.setId(1L);
        savedGenre.setName("Elettronica/Ambient");

        when(genreRepository.save(any(Genre.class)))
                .thenReturn(savedGenre);

        when(albumRepository.save(any(Album.class)))
                .thenReturn(albumInput);

        albumService.saveAlbum(albumInput);

        // Verifica che il repository dei generi sia stato chiamato per salvare il nuovo genere
        verify(genreRepository, times(1)).save(newGenre);
        // Verifica che il repository degli album sia stato chiamato
        verify(albumRepository, times(1)).save(albumInput);
    }

    @Test
    void testSaveAlbumWithNullAlbumThrowsIllegalArgumentException() {
        assertThatThrownBy(() -> albumService.saveAlbum(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Album cannot be null");

        verifyNoInteractions(albumRepository);
        verifyNoInteractions(genreRepository);
    }
}