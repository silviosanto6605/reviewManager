package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.dto.AlbumRequestDto;
import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.Genre;
import com.silviosanto.reviewManager.service.AlbumService;
import org.junit.jupiter.api.MediaType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AlbumController.class)
class AlbumControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AlbumService albumService;


    @Test
    void testGetAllAlbumsReturnsListAndStatusOk() throws Exception {
        Album album1 = new Album();
        album1.setAlbumName("Souvlaki");
        album1.setArtistName("Slowdive");

        Album album2 = new Album();
        album2.setAlbumName("Untrue");
        album2.setArtistName("Burial");

        when(albumService.getAllAlbums())
                .thenReturn(List.of(album1, album2));


        mockMvc.perform(get("/api/albums"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size()").value(2))
                .andExpect(jsonPath("$[0].albumName").value("Souvlaki"))
                .andExpect(jsonPath("$[1].albumName").value("Untrue"));

        verify(albumService, times(1))
                .getAllAlbums();

    }

    @Test
    void testCreateAlbumWithValidDataReturnsCreated() throws Exception {
        AlbumRequestDto requestDto = new AlbumRequestDto(
                "Souvlaki",
                "Slowdive",
                LocalDate.of(1993, 5, 17),
                8.5,
                null,
                "Shoegaze",
                "Vinyl"
        );

        Genre genre = new Genre();
        genre.setName("Shoegaze");
        Album savedAlbum = requestDto.toEntity(genre);

        when(albumService.saveAlbumFromDto(any(AlbumRequestDto.class)))
                .thenReturn(savedAlbum);

        mockMvc.perform(post("/api/albums")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.albumName").value("Souvlaki"))
                .andExpect(jsonPath("$.artistName").value("Slowdive"))
                .andExpect(jsonPath("$.genreName").value("Shoegaze"))
                .andExpect(jsonPath("$.ownedFormat").value("Vinyl"));

        verify(albumService, times(1)).saveAlbumFromDto(any(AlbumRequestDto.class));
    }

    @Test
    void testCreaAlbumWithMissingNamesReturnsBadRequest() throws Exception {
        AlbumRequestDto invalidDto = new AlbumRequestDto(
                "", // viola @NotBlank
                "", // viola @NotBlank
                null,
                8.0,
                null,
                null,
                null
        );

        mockMvc.perform(post("/api/albums")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(invalidDto)))
                .andExpect(status().isBadRequest());

        verify(albumService, never()).saveAlbumFromDto(any(AlbumRequestDto.class));
    }

    @Test
    void testCreateAlbumWithMarkAboveLimitReturnsBadRequest() throws Exception {
        AlbumRequestDto invalidDto = new AlbumRequestDto(
                "Ride the Lightning",
                "Metallica",
                null,
                12.0, // Viola @Max(10) su AlbumRequestDto
                null,
                "Thrash Metal",
                "Vinyl"
        );

        mockMvc.perform(post("/api/albums")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(invalidDto)))
                .andExpect(status().isBadRequest());

        verify(albumService, never()).saveAlbumFromDto(any(AlbumRequestDto.class));
    }
    @Test
    void testCreateAlbumWhenInputInvalidReturnsCustomErrorResponse() throws Exception {
        AlbumRequestDto invalidAlbumDto =
                new AlbumRequestDto(null,null,null,null,null,null,null);
        // fields are not initialized

        mockMvc.perform(post("/api/albums")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(invalidAlbumDto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Errore di validazione dei dati"))
                .andExpect(jsonPath("$.errors.albumName").value("Il nome dell'album non può essere vuoto"))
                .andExpect(jsonPath("$.errors.artistName").value("Il nome dell'artista non può essere vuoto"));

        verify(albumService,never()).saveAlbumFromDto(any(AlbumRequestDto.class));
    }
}