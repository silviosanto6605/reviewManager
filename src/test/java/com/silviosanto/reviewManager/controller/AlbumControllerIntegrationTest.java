package com.silviosanto.reviewManager.controller;


import com.silviosanto.reviewManager.dto.AlbumRequestDto;
import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.Genre;
import com.silviosanto.reviewManager.repository.AlbumRepository;
import com.silviosanto.reviewManager.repository.GenreRepository;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AlbumControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AlbumRepository albumRepository;

    @Autowired
    private GenreRepository genreRepository;

    @Test
    void testCreateFullFlowPersistInDatabase() throws Exception {
        AlbumRequestDto requestDto = new AlbumRequestDto(
                "Loveless",
                "My Bloody Valentine",
                LocalDate.of(1991, 11, 4),
                9.5,
                "https://example.com/cover.jpg",
                "Shoegaze",
                "Vinyl"
        );

        mockMvc.perform(post("/api/albums")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.albumName").value("Loveless"))
                .andExpect(jsonPath("$.genreName").value("Shoegaze"))
                .andExpect(jsonPath("$.ownedFormat").value("Vinyl"));

        // Verifica la persistenza effettiva nel DB H2
        assertThat(albumRepository.count()).isEqualTo(1);
        assertThat(genreRepository.count()).isEqualTo(1);

        Album albumPersist = albumRepository.findAll().get(0);
        assertThat(albumPersist.getAlbumName()).isEqualTo("Loveless");
        assertThat(albumPersist.getGenre().getName()).isEqualTo("Shoegaze");
        assertThat(albumPersist.getOwnedFormat()).isEqualTo("Vinyl");
    }

    @Test
    void testGetAllAlbumsWithPersistedDataReturnsList() throws Exception {
        Genre genre = new Genre();
        genre.setName("Trip Hop");
        genreRepository.save(genre);

        Album album = new Album();
        album.setAlbumName("Dummy");
        album.setArtistName("Portishead");
        album.setMark(9.0);
        album.setGenre(genre);
        album.setOwnedFormat("CD");
        albumRepository.save(album);

        mockMvc.perform(get("/api/albums"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].albumName").value("Dummy"))
                .andExpect(jsonPath("$[0].genreName").value("Trip Hop"))
                .andExpect(jsonPath("$[0].ownedFormat").value("CD"));
    }


}