package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.dto.AlbumRequestDto;
import com.silviosanto.reviewManager.dto.AlbumResponseDto;
import com.silviosanto.reviewManager.dto.GenreCsvRow;
import com.silviosanto.reviewManager.model.Genre;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class CsvService {

    private static final String CSV_HEADER = "id,albumName,artistName,listenDate,mark,urlCover,genreName,ownedFormat,releaseDate";
    private static final String GENRE_CSV_HEADER = "name,color";
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    public List<AlbumRequestDto> parseCsv(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("CSV file cannot be null or empty");
        }

        List<AlbumRequestDto> dtos = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line = reader.readLine(); // Riga di intestazione
            boolean hasRelease = line != null && line.trim().endsWith(",releaseDate");

            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;

                List<String> tokens = parseCsvLine(line);

                // Supporta file con e senza id iniziale, e i vecchi file senza data di uscita
                int offset = hasRelease ? tokens.size() - 8 : (tokens.size() >= 8) ? 1 : 0;
                if (offset < 0 || tokens.size() < 7 + offset) continue;

                String albumName = tokens.get(offset);
                String artistName = tokens.get(offset + 1);

                String dateStr = tokens.get(offset + 2);
                LocalDate listenDate = (!dateStr.isBlank()) ? LocalDate.parse(dateStr, DATE_FORMATTER) : null;

                String markStr = tokens.get(offset + 3);
                Double mark = (!markStr.isBlank()) ? Double.parseDouble(markStr.replace(",", ".")) : null;

                String urlCover = (!tokens.get(offset + 4).isBlank()) ? tokens.get(offset + 4) : null;
                String genreName = (!tokens.get(offset + 5).isBlank()) ? tokens.get(offset + 5) : null;
                String ownedFormat = (!tokens.get(offset + 6).isBlank()) ? tokens.get(offset + 6) : null;

                String releaseDate = hasRelease && !tokens.get(offset + 7).isBlank() ? tokens.get(offset + 7) : null;

                dtos.add(new AlbumRequestDto(albumName, artistName, listenDate, mark, urlCover, genreName, ownedFormat, releaseDate));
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

                writer.printf("%s,%s,%s,%s,%s,%s,%s,%s,%s%n",
                        a.id() != null ? a.id().toString() : "",
                        escapeField(a.albumName()),
                        escapeField(a.artistName()),
                        formattedDate,
                        a.mark() != null ? a.mark().toString() : "",
                        escapeField(a.urlCover()),
                        escapeField(a.genreName()),
                        escapeField(a.copies().isEmpty() ? a.ownedFormat() : PhysicalCopies.toText(a.copies())),
                        ReleaseDates.toItalian(a.releaseDate())
                );
            }
            writer.flush();
            return new ByteArrayInputStream(out.toByteArray());
        }
    }

    /**
     * Le colonne "name" e "color" sono cercate per nome: l'ordine non conta e le altre (come l'id
     * esportato da phpMyAdmin) sono ignorate. Una riga errata annulla l'intero import.
     */
    public List<GenreCsvRow> parseGenresCsv(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Il file CSV dei generi è vuoto");
        }

        List<GenreCsvRow> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String header = reader.readLine();
            // Excel può aggiungere un carattere invisibile (BOM) all'inizio del file.
            List<String> columns = header == null ? List.of()
                    : parseCsvLine(header.replace("\uFEFF", "").toLowerCase(Locale.ROOT));
            int nameColumn = columns.indexOf("name");
            int colorColumn = columns.indexOf("color");
            if (nameColumn < 0 || colorColumn < 0) {
                throw new IllegalArgumentException(
                        "File dei generi non valido: la prima riga deve contenere le colonne " + GENRE_CSV_HEADER);
            }

            String line;
            for (int number = 2; (line = reader.readLine()) != null; number++) {
                if (line.isBlank()) continue;
                List<String> tokens = parseCsvLine(line);
                if (tokens.size() != columns.size() || tokens.get(nameColumn).isBlank()
                        || !tokens.get(colorColumn).matches("#[0-9a-fA-F]{6}")) {
                    throw new IllegalArgumentException(
                            "File dei generi non valido alla riga " + number + ": servono un nome e un colore come #6366f1");
                }
                rows.add(new GenreCsvRow(tokens.get(nameColumn), tokens.get(colorColumn)));
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Errore durante la lettura del file CSV: " + e.getMessage(), e);
        }
        return rows;
    }

    public byte[] writeGenresCsv(List<Genre> genres) {
        StringBuilder csv = new StringBuilder(GENRE_CSV_HEADER).append("\r\n");
        for (Genre genre : genres) {
            csv.append(escapeField(genre.getName())).append(',').append(escapeField(genre.getColor())).append("\r\n");
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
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