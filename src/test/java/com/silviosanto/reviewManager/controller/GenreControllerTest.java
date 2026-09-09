package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.model.Genre;
import com.silviosanto.reviewManager.service.GenreService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
class GenreControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GenreService genreService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void testGetAllGenresReturnsList() throws Exception {
        Genre g1 = new Genre("Rock", "#ef4444");
        g1.setId(1L);

        when(genreService.getAllGenres()).thenReturn(List.of(g1));

        mockMvc.perform(get("/api/genres"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Rock"))
                .andExpect(jsonPath("$[0].color").value("#ef4444"));

        verify(genreService, times(1)).getAllGenres();
    }

    @Test
    void testUpdateGenreReturnsUpdatedEntity() throws Exception {
        Genre updated = new Genre("Shoegaze", "#a855f7");
        updated.setId(1L);

        when(genreService.updateGenre(1L, "Shoegaze", "#a855f7")).thenReturn(updated);

        mockMvc.perform(put("/api/genres/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "Shoegaze", "color", "#a855f7"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Shoegaze"))
                .andExpect(jsonPath("$.color").value("#a855f7"));

        verify(genreService, times(1)).updateGenre(1L, "Shoegaze", "#a855f7");
    }

    @Test
    void testDeleteGenreReturnsNoContent() throws Exception {
        doNothing().when(genreService).deleteGenreWithFallback(2L);

        mockMvc.perform(delete("/api/genres/2"))
                .andExpect(status().isNoContent());

        verify(genreService, times(1)).deleteGenreWithFallback(2L);
    }
}