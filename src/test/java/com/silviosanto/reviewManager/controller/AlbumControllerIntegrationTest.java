package com.silviosanto.reviewManager.controller;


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
        Genre genre = new Genre();
        genre.setName("Shoegaze");

        Album albumInput = new Album();
        albumInput.setAlbumName("Loveless");
        albumInput.setArtistName("My Bloody Valentine");
        albumInput.setMark(9.5);
        albumInput.setGenre(genre);


        mockMvc.perform(post("/api/albums")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(albumInput)))

            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.albumName").value("Loveless"))
            .andExpect(jsonPath("$.genre.name").value("Shoegaze"));

        assertThat(albumRepository.count()).isEqualTo(1);
        assertThat(genreRepository.count()).isEqualTo(1);

        Album albumPersist = albumRepository.findAll().get(0);
        assertThat(albumPersist.getAlbumName()).isEqualTo("Loveless");
        assertThat(albumPersist.getGenre().getName()).isEqualTo("Shoegaze");
    }

    @Test
    void testGetAllAlbumsWithPersistedDataReturnsList() throws Exception {
        Album album = new Album();
        album.setAlbumName("Dummy");
        album.setArtistName("Portishead");
        album.setMark(9.0);
        albumRepository.save(album);

        mockMvc.perform(get("/api/albums"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size()").value(1))
                .andExpect(jsonPath("$[0].albumName").value("Dummy"))
                .andExpect(jsonPath("$[0].artistName").value("Portishead"));
    }


}