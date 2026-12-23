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
    void parseCsvWithCommasInTitleAndArtistParsesCorrectly() {
        String csvContent = """
                id,albumName,artistName,listenDate,mark,urlCover,genreName,ownedFormat
                1,"Willoughby Tucker, I'll Always Love You","Black Country, New Road",04/09/2026,8.5,http://cover.jpg,Rock,Vinyl
                """;

        MockMultipartFile file = new MockMultipartFile(
                "file", "albums.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8)
        );

        List<AlbumRequestDto> result = csvService.parseCsv(file);

        assertThat(result).hasSize(1);
        AlbumRequestDto dto = result.getFirst();
        assertThat(dto.albumName()).isEqualTo("Willoughby Tucker, I'll Always Love You");
        assertThat(dto.artistName()).isEqualTo("Black Country, New Road");
        assertThat(dto.listenDate()).isEqualTo(LocalDate.of(2026, 9, 4));
        assertThat(dto.mark()).isEqualTo(8.5);
    }

    @Test
    void parseCsvWhenInvalidTwoDigitYearFormatThrowsException() {
        String csvContent = """
                id,albumName,artistName,listenDate,mark,urlCover,genreName,ownedFormat
                1,Souvlaki,Slowdive,15/05/93,9.5,http://cover.jpg,Shoegaze,Vinyl
                """;

        MockMultipartFile file = new MockMultipartFile(
                "file", "albums.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8)
        );

        assertThatThrownBy(() -> csvService.parseCsv(file))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Errore durante il parsing del file CSV");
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
                    .isEqualTo("id,albumName,artistName,listenDate,mark,urlCover,genreName,ownedFormat,releaseDate");

            assertThat(row)
                    .isEqualTo("42,Loveless,My Bloody Valentine,04/11/1991,9.5,http://cover.jpg,Shoegaze,Vinyl,");

            assertThat(reader.readLine())
                    .isNull();
        }
    }

    @Test
    void writeCsvEscapesFieldsWithCommas() throws Exception {
        AlbumResponseDto dto = new AlbumResponseDto(
                1L,
                "Music, Fashion, Film",
                "Black Country, New Road",
                LocalDate.of(2026, 9, 4),
                8.0,
                null,
                "Post-Rock",
                "Vinyl"
        );

        ByteArrayInputStream inputStream = csvService.writeCsv(List.of(dto));

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            reader.readLine(); // Salta header
            String row = reader.readLine();

            assertThat(row)
                    .isEqualTo("1,\"Music, Fashion, Film\",\"Black Country, New Road\",04/09/2026,8.0,,Post-Rock,Vinyl,");
        }
    }
}