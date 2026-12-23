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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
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
    void genreIsOptionalOnCreateUpdateAndImport() throws Exception {
        String json = "{\"albumName\":\"Senza Genere\",\"artistName\":\"Artista\",\"genreName\":\" \"}";
        mockMvc.perform(post("/api/albums").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.genreName").isEmpty());
        Long id = albumRepository.findAll().getFirst().getId();
        mockMvc.perform(put("/api/albums/" + id).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk());

        String csv = "albumName,artistName,listenDate,mark,urlCover,genreName,ownedFormat\nAltro Album,Artista,,8,,,CD\n";
        mockMvc.perform(multipart("/api/albums/import/csv").file(
                        new MockMultipartFile("file", "a.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$[0].genreName").isEmpty());
        assertThat(genreRepository.count()).isZero();
    }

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

        assertThat(albumRepository.count()).isEqualTo(1);
        assertThat(genreRepository.count()).isEqualTo(1);

        Album albumPersist = albumRepository.findAll().getFirst();
        assertThat(albumPersist.getAlbumName()).isEqualTo("Loveless");
        assertThat(albumPersist.getGenre().getName()).isEqualTo("Shoegaze");
        assertThat(albumPersist.getGenre().getColor()).isNotBlank();
        assertThat(albumPersist.getOwnedFormat()).isEqualTo("Vinyl");
    }

    @Test
    void testGetAllAlbumsWithFiltersReturnsFilteredResultsFromDatabase() throws Exception {
        Genre shoegaze = new Genre("Shoegaze", "#a855f7");
        genreRepository.save(shoegaze);

        Genre electronic = new Genre("Electronic", "#06b6d4");
        genreRepository.save(electronic);

        Album matchingAlbum = new Album();
        matchingAlbum.setAlbumName("Souvlaki");
        matchingAlbum.setArtistName("Slowdive");
        matchingAlbum.setMark(9.0);
        matchingAlbum.setGenre(shoegaze);
        albumRepository.save(matchingAlbum);

        Album excludedByMark = new Album();
        excludedByMark.setAlbumName("Just for a Day");
        excludedByMark.setArtistName("Slowdive");
        excludedByMark.setMark(7.0);
        excludedByMark.setGenre(shoegaze);
        albumRepository.save(excludedByMark);

        Album excludedByGenre = new Album();
        excludedByGenre.setAlbumName("Untrue");
        excludedByGenre.setArtistName("Burial");
        excludedByGenre.setMark(9.5);
        excludedByGenre.setGenre(electronic);
        albumRepository.save(excludedByGenre);

        mockMvc.perform(get("/api/albums")
                        .param("genre", "shoegaze")
                        .param("minMark", "8.0")
                        .param("search", "slow")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].albumName").value("Souvlaki"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void getAlbumByIdWhenExistsReturnFromDatabase() throws Exception {
        Album album = new Album();
        album.setAlbumName("Vespertine");
        album.setArtistName("Björk");
        album.setMark(9.5);
        album.setOwnedFormat("Vinyl");
        Album saved = albumRepository.save(album);

        mockMvc.perform(get("/api/albums/{id}", saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(saved.getId()))
                .andExpect(jsonPath("$.albumName").value("Vespertine"))
                .andExpect(jsonPath("$.artistName").value("Björk"))
                .andExpect(jsonPath("$.ownedFormat").value("Vinyl"));
    }

    @Test
    void getAlbumByIdWhenNotFoundThrowsResourceNotFoundReturns404() throws Exception {
        mockMvc.perform(get("/api/albums/{id}", 9999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Album non trovato con id: 9999"));
    }

    @Test
    void deleteAlbumWhenExistsDeleteFromDatabase() throws Exception {
        Album album = new Album();
        album.setAlbumName("Geogaddi");
        album.setArtistName("Boards of Canada");
        album.setMark(9.0);
        Album saved = albumRepository.save(album);

        Long savedId = saved.getId();
        assertThat(albumRepository.existsById(savedId)).isTrue();

        mockMvc.perform(delete("/api/albums/{id}", savedId))
                .andExpect(status().isNoContent());

        assertThat(albumRepository.existsById(savedId)).isFalse();
    }

    @Test
    void deleteAlbumWhenNotExistingReturn404() throws Exception {
        mockMvc.perform(delete("/api/albums/{id}", 9999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void testUpdateAlbumPersistsChangesInDatabase() throws Exception {
        Album album = new Album();
        album.setAlbumName("Original Title");
        album.setArtistName("Original Artist");
        album.setMark(6.0);
        Album saved = albumRepository.save(album);

        AlbumRequestDto updateDto = new AlbumRequestDto(
                "Updated Title", "Updated Artist", LocalDate.of(2000, 1, 1), 9.0, null, "Electronic", "CD"
        );

        mockMvc.perform(put("/api/albums/{id}", saved.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.albumName").value("Updated Title"))
                .andExpect(jsonPath("$.genreName").value("Electronic"));

        Album reloaded = albumRepository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getAlbumName()).isEqualTo("Updated Title");
        assertThat(reloaded.getArtistName()).isEqualTo("Updated Artist");
        assertThat(reloaded.getMark()).isEqualTo(9.0);
        assertThat(reloaded.getGenre().getName()).isEqualTo("Electronic");
    }

    @Test
    void testResetDatabaseEndpointWipesAllData() throws Exception {
        Genre genre = genreRepository.save(new Genre("Rock", "#ef4444"));

        Album album = new Album();
        album.setAlbumName("Nevermind");
        album.setArtistName("Nirvana");
        album.setGenre(genre);
        albumRepository.save(album);

        assertThat(albumRepository.count()).isEqualTo(1);
        assertThat(genreRepository.count()).isEqualTo(1);

        mockMvc.perform(delete("/api/albums/reset"))
                .andExpect(status().isNoContent());

        assertThat(albumRepository.count()).isEqualTo(0);
        assertThat(genreRepository.count()).isEqualTo(0);
    }

    @Test
    void testImportAndExportCsvIntegrationFlow() throws Exception {
        String csvContent = """
            albumName,artistName,listenDate,mark,urlCover,genreName,ownedFormat
            Loveless,My Bloody Valentine,04/11/1991,9.5,http://cover.jpg,Shoegaze,Vinyl
            """;

        MockMultipartFile multipartFile = new MockMultipartFile(
                "file", "albums.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/albums/import/csv").file(multipartFile))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].albumName").value("Loveless"))
                .andExpect(jsonPath("$[0].genreName").value("Shoegaze"));

        assertThat(albumRepository.count()).isEqualTo(1);

        mockMvc.perform(get("/api/albums/export/csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=albums.csv"))
                .andExpect(content().contentType("text/csv"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Loveless,My Bloody Valentine,04/11/1991,9.5")));
    }
}