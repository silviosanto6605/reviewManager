package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.config.PhysicalCopiesMigration;
import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.PhysicalCopy;
import com.silviosanto.reviewManager.repository.AlbumRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
class PhysicalCopiesIntegrationTest {

    private static final PhysicalCopy REISSUE = new PhysicalCopy("Vinyl", "Ristampa 2016, 180 g");
    private static final PhysicalCopy ORIGINAL = new PhysicalCopy("Vinyl", "Prima stampa (IT)");
    private static final PhysicalCopy CD = new PhysicalCopy("CD", null);

    @Autowired MockMvc mockMvc;
    @Autowired AlbumRepository albums;
    @Autowired JdbcTemplate jdbc;
    @Autowired PhysicalCopiesMigration migration;

    @BeforeEach
    void clean() {
        albums.deleteAll();
    }

    private void create(String copies) throws Exception {
        mockMvc.perform(post("/api/albums").contentType(MediaType.APPLICATION_JSON)
                .content("{\"albumName\":\"Disco\",\"artistName\":\"Gruppo\",\"copies\":" + copies + "}")).andExpect(status().isCreated());
    }

    private void importCsv(String csv) throws Exception {
        mockMvc.perform(multipart("/api/albums/import/csv").file(
                new MockMultipartFile("file", csv.getBytes(StandardCharsets.UTF_8)))).andExpect(status().isCreated());
    }

    private String exportCsv() throws Exception {
        return new String(mockMvc.perform(get("/api/albums/export/csv")).andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    private Album only() {
        List<Album> all = albums.findAll();
        assertThat(all).hasSize(1);
        return all.getFirst();
    }

    @Test
    void severalCopiesSurviveSavingExportAndImport() throws Exception {
        create("[{\"format\":\"Vinyl\",\"edition\":\"Ristampa 2016, 180 g\"},{\"format\":\"vinile\",\"edition\":\"Prima stampa [IT]\"},{\"format\":\"CD\"}]");
        assertThat(only().getCopies()).containsExactly(REISSUE, ORIGINAL, CD);
        assertThat(only().getOwnedFormat()).isEqualTo("Vinyl | CD");

        String csv = exportCsv();
        albums.deleteAll();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM album_copies", Integer.class)).isZero();
        importCsv(csv);
        assertThat(only().getCopies()).containsExactly(REISSUE, ORIGINAL, CD);
    }

    @Test
    void oldCsvFilesAreAcceptedAndDoNotEraseEditions() throws Exception {
        String old = "id,albumName,artistName,listenDate,mark,urlCover,genreName,ownedFormat\n1,Disco,Gruppo,,8,,,%s\n";
        importCsv(old.formatted("Vinyl"));
        assertThat(only().getCopies()).containsExactly(new PhysicalCopy("Vinyl", null));

        albums.deleteAll();
        create("[{\"format\":\"Vinyl\",\"edition\":\"Ristampa 2016, 180 g\"}]");
        importCsv(old.formatted("Vinyl"));
        assertThat(only().getCopies()).containsExactly(REISSUE);
        importCsv(old.formatted("Non Posseduto"));
        assertThat(only().getCopies()).isEmpty();
    }

    @Test
    void copiesCanBeChangedAndRemoved() throws Exception {
        create("[{\"format\":\"Vinyl\"},{\"format\":\"CD\"}]");
        String url = "/api/albums/" + only().getId();
        mockMvc.perform(put(url).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"albumName\":\"Disco\",\"artistName\":\"Gruppo\",\"copies\":[{\"format\":\"Cassette\"}]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.copies.length()").value(1));
        assertThat(only().getCopies()).containsExactly(new PhysicalCopy("Cassette", null));

        mockMvc.perform(put(url).contentType(MediaType.APPLICATION_JSON)
                .content("{\"albumName\":\"Disco\",\"artistName\":\"Gruppo\",\"copies\":[]}")).andExpect(status().isOk());
        assertThat(only().getOwnedFormat()).isEqualTo("Non Posseduto");
    }

    @Test
    void invalidFormatsAreRejected() throws Exception {
        mockMvc.perform(post("/api/albums").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"albumName\":\"Disco\",\"artistName\":\"Gruppo\",\"copies\":[{\"format\":\" \"}]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void migrationConvertsTheOldSingleFormatOnlyOnce() {
        jdbc.update("INSERT INTO albums (album_name, artist_name, owned_format) VALUES ('A','x','Vinyl'), ('B','x','CD'), ('C','x','Non Posseduto'), ('D','x',NULL)");
        migration.run(null);
        migration.run(null);
        assertThat(albums.findAll()).extracting(Album::getCopies).containsExactlyInAnyOrder(
                List.of(new PhysicalCopy("Vinyl", null)), List.of(CD), List.of(), List.of());
    }
}
