package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.dto.AlbumRequestDto;
import com.silviosanto.reviewManager.dto.AlbumResponseDto;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;

@Service
public class CsvService {

    private static final String CSV_HEADER = "id,albumName,artistName,listenDate,mark,urlCover,genreName,ownedFormat";
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    public List<AlbumRequestDto> parseCsv(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("CSV file cannot be null or empty");
        }

        List<AlbumRequestDto> dtos = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line = reader.readLine(); // Salta la riga di intestazione

            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;

                List<String> tokens = parseCsvLine(line);

                // Supporta sia 8 colonne (con id iniziale) che 7 colonne (senza id)
                int offset = (tokens.size() >= 8) ? 1 : 0;
                if (tokens.size() < 7 + offset) continue;

                String albumName = tokens.get(offset);
                String artistName = tokens.get(offset + 1);

                String dateStr = tokens.get(offset + 2);
                LocalDate listenDate = (!dateStr.isBlank()) ? LocalDate.parse(dateStr, DATE_FORMATTER) : null;

                String markStr = tokens.get(offset + 3);
                Double mark = (!markStr.isBlank()) ? Double.parseDouble(markStr.replace(",", ".")) : null;

                String urlCover = (!tokens.get(offset + 4).isBlank()) ? tokens.get(offset + 4) : null;
                String genreName = (!tokens.get(offset + 5).isBlank()) ? tokens.get(offset + 5) : null;
                String ownedFormat = (!tokens.get(offset + 6).isBlank()) ? tokens.get(offset + 6) : null;

                dtos.add(new AlbumRequestDto(albumName, artistName, listenDate, mark, urlCover, genreName, ownedFormat));
            }
        } catch (Exception e) {
            throw new IllegalArgumentException("Errore durante il parsing del file CSV: " + e.getMessage(), e);
        }

        return dtos;
    }

    public ByteArrayInputStream writeCsv(List<AlbumResponseDto> albums) {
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

    private List<String> parseCsvLine(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);

            if (c == '\"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '\"') {
                    sb.append('\"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                tokens.add(sb.toString().trim());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        tokens.add(sb.toString().trim());
        return tokens;
    }

    private String escapeField(String data) {
        if (data == null) return "";
        if (data.contains(",") || data.contains("\"") || data.contains("\n")) {
            return "\"" + data.replace("\"", "\"\"") + "\"";
        }
        return data;
    }
}