package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.model.Genre;
import com.silviosanto.reviewManager.repository.GenreRepository;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Transactional
class GenreCsvIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private GenreRepository genreRepository;

    private ResultActions upload(String csv) throws Exception {
        return mockMvc.perform(multipart("/api/genres/import/csv").file(
                new MockMultipartFile("file", "genres.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8))));
    }

    @Test
    void exportThenImportRestoresNamesAndColors() throws Exception {
        genreRepository.save(new Genre("Rock", "#ef4444"));
        genreRepository.save(new Genre("Pop, \"Città\"", "#3b82f6"));

        String csv = new String(mockMvc.perform(get("/api/genres/export/csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("genres.csv")))
                .andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);

        genreRepository.deleteAll();
        genreRepository.flush();

        upload(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.length()").value(2));
        assertThat(genreRepository.findAll()).extracting(Genre::getName, Genre::getColor)
                .containsExactlyInAnyOrder(tuple("Rock", "#ef4444"), tuple("Pop, \"Città\"", "#3b82f6"));
    }

    @Test
    void importUpdatesExistingGenresAndKeepsTheOthers() throws Exception {
        Long rockId = genreRepository.save(new Genre("Rock", "#6366f1")).getId();
        genreRepository.save(new Genre("Jazz", "#111111"));

        // BOM iniziale: lo aggiunge Excel quando salva in UTF-8.
        upload("\uFEFFname,color\r\nrock,#EF4444\r\nMetal,#000000\r\n").andExpect(status().isCreated());

        assertThat(genreRepository.findById(rockId).orElseThrow().getColor()).isEqualTo("#EF4444");
        assertThat(genreRepository.findAll()).extracting(Genre::getName)
                .containsExactlyInAnyOrder("Rock", "Jazz", "Metal");
    }

    @Test
    void phpMyAdminExportIsAccepted() throws Exception {
        upload("\"id\",\"color\",\"name\"\n\"19\",\"#06b6d4\",\"Funk / Disco\"\n22,#334155,Metal\n")
                .andExpect(status().isCreated());

        assertThat(genreRepository.findAll()).extracting(Genre::getName, Genre::getColor)
                .containsExactlyInAnyOrder(tuple("Funk / Disco", "#06b6d4"), tuple("Metal", "#334155"));
    }

    @Test
    void invalidFilesAreRejectedWithoutChanges() throws Exception {
        upload("name,color\nMetal,#000000\nRock,rosso\n").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("riga 3")));
        upload("id,albumName,artistName\n1,Album,Artista\n").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("name,color")));
        upload("").andExpect(status().isBadRequest());
        assertThat(genreRepository.count()).isZero();
    }
}
