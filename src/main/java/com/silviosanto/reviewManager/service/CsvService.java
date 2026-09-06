package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.dto.AlbumRequestDto;
import com.silviosanto.reviewManager.dto.AlbumResponseDto;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
public class CsvService {
    private static final String CSV_HEADER = "id,albumName,artistName,listenDate,mark,urlCover,genreName,ownedFormat";
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public List<AlbumRequestDto> parseCsv(MultipartFile file){
        if (file == null || file.isEmpty())
            throw new IllegalArgumentException("CSV file cannot be null or empty");

        List<AlbumRequestDto> dtos = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line = reader.readLine(); // Salta la riga di intestazione

            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;

                String[] tokens = line.split(",", -1);

                // Gestisce sia il formato a 8 colonne con ID (export) sia quello a 7 colonne senza ID
                int offset = (tokens.length >= 8) ? 1 : 0;
                if (tokens.length < 7 + offset) continue;

                String albumName = tokens[offset].trim();
                String artistName = tokens[offset + 1].trim();

                String dateStr = tokens[offset + 2].trim();
                LocalDate listenDate = (!dateStr.isBlank()) ? LocalDate.parse(dateStr, DATE_FORMATTER) : null;

                String markStr = tokens[offset + 3].trim();
                Double mark = (!markStr.isBlank()) ? Double.parseDouble(markStr) : null;

                String urlCover = (!tokens[offset + 4].isBlank()) ? tokens[offset + 4].trim() : null;
                String genreName = (!tokens[offset + 5].isBlank()) ? tokens[offset + 5].trim() : null;
                String ownedFormat = (!tokens[offset + 6].isBlank()) ? tokens[offset + 6].trim() : null;

                dtos.add(new AlbumRequestDto(albumName, artistName, listenDate, mark, urlCover, genreName, ownedFormat));
            }
        } catch (Exception e) {
            throw new IllegalArgumentException("Errore durante il parsing del file CSV: " + e.getMessage());
        }

        return dtos;
    }

    public ByteArrayInputStream writeCsv(List<AlbumResponseDto> albums){
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        try (PrintWriter writer = new PrintWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
            writer.println(CSV_HEADER);

            for (AlbumResponseDto a : albums) {
                String formattedDate = a.listenDate() != null ? a.listenDate().format(DATE_FORMATTER) : "";

                writer.printf("%s,%s,%s,%s,%s,%s,%s,%s%n",
                        a.id() != null ? a.id().toString() : "",
                        escapeField(a.albumName()),
                        escapeField(a.artistName()),
                        formattedDate,
                        a.mark() != null ? a.mark().toString() : "",
                        escapeField(a.urlCover()),
                        escapeField(a.genreName()),
                        escapeField(a.ownedFormat())
                );
            }
            writer.flush();
            return new ByteArrayInputStream(out.toByteArray());
        }
    }

    private String escapeField(String data) {
        if (data == null) return "";
        return data.replace(",", " ");
    }

}
