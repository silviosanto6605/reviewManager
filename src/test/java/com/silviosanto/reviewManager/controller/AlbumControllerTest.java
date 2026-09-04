package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.service.AlbumService;
import org.junit.jupiter.api.MediaType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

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
        Album albumInput = new Album();
        albumInput.setAlbumName("Souvlaki");
        albumInput.setArtistName("Slowdive");
        albumInput.setMark(8.5);

        when(albumService.saveAlbum(any(Album.class)))
                .thenReturn(albumInput);

        mockMvc.perform(
                post("/api/albums")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(albumInput))

        ).andExpect(status().isCreated());

        verify(albumService, times(1)).saveAlbum(any(Album.class));
    }

    @Test
    void testCreaAlbum_WithMissingNames_ReturnsBadRequest() throws Exception {
        Album albumInput = new Album();
        albumInput.setMark(8.0);

        mockMvc.perform(post("/api/albums")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(albumInput)))
                .andExpect(status().isBadRequest());

        verify(albumService, never()).saveAlbum(any(Album.class));
    }

    @Test
    void testCreaAlbum_WithMarkAboveLimit_ReturnsBadRequest() throws Exception {
        Album albumInput = new Album();
        albumInput.setAlbumName("Ride the Lightning");
        albumInput.setArtistName("Metallica");
        albumInput.setMark(12.0); // Viola @Max(10)

        mockMvc.perform(post("/api/albums")
                        .contentType(String.valueOf(MediaType.APPLICATION_JSON))
                        .content(objectMapper.writeValueAsString(albumInput)))
                .andExpect(status().isBadRequest());

        verify(albumService, never()).saveAlbum(any(Album.class));
    }

}