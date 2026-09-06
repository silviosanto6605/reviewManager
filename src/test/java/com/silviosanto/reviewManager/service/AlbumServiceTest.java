package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.dto.AlbumRequestDto;
import com.silviosanto.reviewManager.dto.AlbumResponseDto;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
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
    public void testSaveAlbumFromDtoWithNewGenre() {
        AlbumRequestDto dto = new AlbumRequestDto(
                "Untrue", "Burial", null, 9.0, null, "Dubstep", "Vinyl"
        );

        Genre savedGenre = new Genre();
        savedGenre.setId(1L);
        savedGenre.setName("Dubstep");

        when(genreRepository.findByNameIgnoreCase("Dubstep")).thenReturn(Optional.empty());
        when(genreRepository.save(any(Genre.class))).thenReturn(savedGenre);
        when(albumRepository.save(any(Album.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AlbumResponseDto result = albumService.saveAlbumFromDto(dto);

        assertThat(result.albumName()).isEqualTo("Untrue");
        assertThat(result.genreName()).isEqualTo("Dubstep");
        verify(genreRepository, times(1)).findByNameIgnoreCase("Dubstep");
        verify(genreRepository, times(1)).save(any(Genre.class));
        verify(albumRepository, times(1)).save(any(Album.class));
    }

    @Test
    void testSaveAlbumFromDtoWhenGenreAlreadyExistsReusesExistingGenre() {
        AlbumRequestDto dto = new AlbumRequestDto(
                "Kind of Blue", "Miles Davis", null, 10.0, null, "Jazz", "Vinyl"
        );

        Genre existingGenre = new Genre();
        existingGenre.setId(5L);
        existingGenre.setName("Jazz");

        when(genreRepository.findByNameIgnoreCase("Jazz")).thenReturn(Optional.of(existingGenre));
        when(albumRepository.save(any(Album.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AlbumResponseDto result = albumService.saveAlbumFromDto(dto);

        assertThat(result.genreName()).isEqualTo("Jazz");
        verify(genreRepository, times(1)).findByNameIgnoreCase("Jazz");
        verify(genreRepository, never()).save(any(Genre.class));
        verify(albumRepository, times(1)).save(any(Album.class));
    }

    @Test
    void testSaveAlbumWithNullAlbumDtoThrowsIllegalArgumentException() {
        assertThatThrownBy(() -> albumService.saveAlbumFromDto(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("DTO cannot be null");

        verifyNoInteractions(albumRepository);
        verifyNoInteractions(genreRepository);
    }


    @Test
    void testGetAllAlbumsWithFiltersCallsRepositoryAndReturnsPagedDto() {
        Pageable pageable = PageRequest.of(0, 10);
        String genre = "  Shoegaze  ";
        Double minMark = 8.5;
        String search = "  Slowdive  ";

        Album album = new Album();
        album.setAlbumName("Souvlaki");
        album.setArtistName("Slowdive");

        Page<Album> mockPage = new PageImpl<>(List.of(album), pageable, 1);

        when(albumRepository.findByFilters("Shoegaze", 8.5, "Slowdive", pageable))
                .thenReturn(mockPage);

        Page<AlbumResponseDto> result = albumService.getAllAlbums(genre, minMark, search, pageable);

        assertThat(result).isNotNull();
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().getFirst().albumName()).isEqualTo("Souvlaki");

        verify(albumRepository, times(1))
                .findByFilters("Shoegaze", 8.5, "Slowdive", pageable);
    }
    @Test
    void testGetAlbumByIdExistingReturnsAlbumDto() {
        Long id = 1L;
        Album mockAlbum = new Album();
        mockAlbum.setAlbumName("Dummy");
        mockAlbum.setArtistName("Portishead");

        when(albumRepository.findById(id)).thenReturn(Optional.of(mockAlbum));

        AlbumResponseDto result = albumService.getAlbumById(id);

        assertThat(result).isNotNull();
        assertThat(result.albumName()).isEqualTo("Dummy");
        assertThat(result.artistName()).isEqualTo("Portishead");
        verify(albumRepository, times(1)).findById(id);
    }

    @Test
    void testGetAlbumByIdNotFoundThrowsResourceNotFoundException() {
        Long id = 999L;
        when(albumRepository.findById(id))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> albumService.getAlbumById(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Album non trovato con id: " + id);

        verify(albumRepository, times(1))
                .findById(id);
    }

    @Test
    void testDeleteAlbumWhenAlbumExistsDeletesSuccessfully() {
        Long id = 1L;
        when(albumRepository.existsById(id)).thenReturn(true);

        albumService.deleteAlbum(id);

        verify(albumRepository, times(1)).existsById(id);
        verify(albumRepository, times(1)).deleteById(id);
    }

    @Test
    void testDeleteAlbumWhenNotFoundThrowsResourceNotFoundException() {
        Long id = 999L;
        when(albumRepository.existsById(id)).thenReturn(false);

        assertThatThrownBy(() -> albumService.deleteAlbum(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Impossibile eliminare: album non trovato con id: " + id);

        verify(albumRepository, times(1)).existsById(id);
        verify(albumRepository, never()).deleteById(anyLong());
    }

    @Test
    void testUpdateAlbumWhenExistsUpdatesAndReturnsDto(){
        Long id = 1L;
        Album existingAlbum = new Album();
        existingAlbum.setAlbumName("Old Name");
        existingAlbum.setArtistName("Old Artist");

        AlbumRequestDto updateDto = new AlbumRequestDto(
                "New Name", "New Artist", null, 9.5, null, "Shoegaze", "Vinyl"
        );

        Genre genre = new Genre();
        genre.setName("Shoegaze");

        when(albumRepository.findById(id))
                .thenReturn(Optional.of(existingAlbum));

        when(genreRepository.findByNameIgnoreCase("Shoegaze"))
                .thenReturn(Optional.of(genre));

        when(albumRepository.save(any(Album.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AlbumResponseDto result = albumService.updateAlbum(id,updateDto);

        assertThat(result.albumName()).isEqualTo("New Name");
        assertThat(result.artistName()).isEqualTo("New Artist");
        assertThat(result.genreName()).isEqualTo("Shoegaze");

        verify(albumRepository, times(1)).findById(id);
        verify(albumRepository, times(1)).save(existingAlbum);
    }

    @Test
    void testUpdateAlbumWhenNotFoundThrowsResourceNotFoundException() {
        Long id = 999L;
        AlbumRequestDto updateDto = new AlbumRequestDto(
                "Name", "Artist", null, 8.0, null, null, null
        );

        when(albumRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> albumService.updateAlbum(id, updateDto))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Album non trovato con id: " + id);

        verify(albumRepository, times(1)).findById(id);
        verify(albumRepository, never()).save(any(Album.class));
    }


    @Test
    void testUpdateAlbumWhenDtoIsNullThrowsIllegalArgumentException() {
        assertThatThrownBy(() -> albumService.updateAlbum(1L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("DTO cannot be null");

        verifyNoInteractions(albumRepository);
    }

    @Test
    void testSaveAlbumsBatchPersistsAllAndResolvesGenres() {
        AlbumRequestDto dto1 = new AlbumRequestDto("Souvlaki", "Slowdive", null, 9.0, null, "Shoegaze", "Vinyl");
        AlbumRequestDto dto2 = new AlbumRequestDto("Pygmalion", "Slowdive", null, 8.5, null, "Shoegaze", "CD");

        Genre genre = new Genre();
        genre.setId(1L);
        genre.setName("Shoegaze");

        when(genreRepository.findByNameIgnoreCase("Shoegaze")).thenReturn(Optional.of(genre));
        when(albumRepository.findAll()).thenReturn(List.of());
        when(albumRepository.saveAll(any())).thenAnswer(invocation -> {
            Iterable<Album> albums = invocation.getArgument(0);
            List<Album> list = new java.util.ArrayList<>();
            albums.forEach(list::add);
            return list;
        });

        List<AlbumResponseDto> result = albumService.saveAlbumsBatch(List.of(dto1, dto2));

        assertThat(result).hasSize(2);
        assertThat(result).extracting(AlbumResponseDto::albumName)
                .containsExactly("Souvlaki", "Pygmalion");

        verify(genreRepository, times(1)).findByNameIgnoreCase("Shoegaze");
        verify(albumRepository, times(1)).findAll();
        verify(albumRepository, times(1)).saveAll(any());
    }

    @Test
    void testSaveAlbumsBatchWhenEmptyOrNullReturnsEmptyList() {
        List<AlbumResponseDto> fromNull = albumService.saveAlbumsBatch(null);
        List<AlbumResponseDto> fromEmpty = albumService.saveAlbumsBatch(List.of());

        assertThat(fromNull).isEmpty();
        assertThat(fromEmpty).isEmpty();
        verifyNoInteractions(albumRepository);
        verifyNoInteractions(genreRepository);
    }

    @Test
    void testGetAllAlbumsListReturnsUnpagedDtoList() {
        Album album = new Album();
        album.setAlbumName("Dummy");
        album.setArtistName("Portishead");

        when(albumRepository.findAll()).thenReturn(List.of(album));

        List<AlbumResponseDto> result = albumService.getAllAlbumsList();

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().albumName()).isEqualTo("Dummy");
        verify(albumRepository, times(1)).findAll();
    }

    @Test
    void testResetDatabaseDeletesAllAlbumsAndGenres() {
        albumService.resetDatabase();

        verify(albumRepository, times(1)).deleteAll();
        verify(genreRepository, times(1)).deleteAll();
    }


}