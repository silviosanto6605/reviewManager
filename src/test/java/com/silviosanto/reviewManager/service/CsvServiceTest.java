package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.dto.AlbumRequestDto;
import com.silviosanto.reviewManager.dto.AlbumResponseDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CsvServiceTest {

    private CsvService csvService;

    @BeforeEach
    void setUp() {
        csvService = new CsvService();
    }

    @Test
    void parseCsvWithValid8ColumnDataParsesCorrectly() {
        String csvContent = """
                id,albumName,artistName,listenDate,mark,urlCover,genreName,ownedFormat
                1,Souvlaki,Slowdive,15/05/1993,9.5,http://cover.jpg,Shoegaze,Vinyl
                """;

        MockMultipartFile file = new MockMultipartFile(
                "file", "albums.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8)
        );

        List<AlbumRequestDto> result = csvService.parseCsv(file);

        assertThat(result).hasSize(1);
        AlbumRequestDto dto = result.getFirst();
        assertThat(dto.albumName()).isEqualTo("Souvlaki");
        assertThat(dto.artistName()).isEqualTo("Slowdive");
        assertThat(dto.listenDate()).isEqualTo(LocalDate.of(1993, 5, 15));
        assertThat(dto.mark()).isEqualTo(9.5);
        assertThat(dto.urlCover()).isEqualTo("http://cover.jpg");
        assertThat(dto.genreName()).isEqualTo("Shoegaze");
        assertThat(dto.ownedFormat()).isEqualTo("Vinyl");
    }

    @Test
    void parseCsvWith7ColumnDataWithoutIdParsesCorrectly() {
        String csvContent = """
                albumName,artistName,listenDate,mark,urlCover,genreName,ownedFormat
                Untrue,Burial,05/11/2007,9.0,,Dubstep,CD
                """;

        MockMultipartFile file = new MockMultipartFile(
                "file", "albums.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8)
        );

        List<AlbumRequestDto> result = csvService.parseCsv(file);

        assertThat(result).hasSize(1);
        AlbumRequestDto dto = result.getFirst();
        assertThat(dto.albumName()).isEqualTo("Untrue");
        assertThat(dto.artistName()).isEqualTo("Burial");
        assertThat(dto.listenDate()).isEqualTo(LocalDate.of(2007, 11, 5));
        assertThat(dto.mark()).isEqualTo(9.0);
        assertThat(dto.urlCover()).isNull();
        assertThat(dto.genreName()).isEqualTo("Dubstep");
        assertThat(dto.ownedFormat()).isEqualTo("CD");
    }

    @Test
    void parseCsvWhenEmptyFileThrowsIllegalArgumentException() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "empty.csv", "text/csv", new byte[0]
        );

        assertThatThrownBy(() -> csvService.parseCsv(file))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("CSV file cannot be null or empty");
    }

    @Test
    void parseCsvWhenNullFileThrowsIllegalArgumentException() {
        assertThatThrownBy(() -> csvService.parseCsv(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("CSV file cannot be null or empty");
    }

    @Test
    void writeCsvGeneratesFormattedCsvStream() throws Exception {
        AlbumResponseDto dto = new AlbumResponseDto(
                42L,
                "Loveless",
                "My Bloody Valentine",
                LocalDate.of(1991, 11, 4),
                9.5,
                "http://cover.jpg",
                "Shoegaze",
                "Vinyl"
        );

        ByteArrayInputStream inputStream = csvService.writeCsv(List.of(dto));

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String header = reader.readLine();
            String row = reader.readLine();

            assertThat(header)
                    .isEqualTo("id,albumName,artistName,listenDate,mark,urlCover,genreName,ownedFormat");

            assertThat(row)
                    .isEqualTo("42,Loveless,My Bloody Valentine,04/11/1991,9.5,http://cover.jpg,Shoegaze,Vinyl");

            assertThat(reader.readLine())
                    .isNull();
        }
    }
}