package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.model.Genre;
import com.silviosanto.reviewManager.service.CsvService;
import com.silviosanto.reviewManager.service.GenreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/genres")
@Tag(name = "Genres", description = "API per la gestione dei generi musicali e dei relativi colori")
public class GenreController {

    private final GenreService genreService;
    private final CsvService csvService;

    public GenreController(GenreService genreService, CsvService csvService) {
        this.genreService = genreService;
        this.csvService = csvService;
    }

    @GetMapping
    @Operation(summary = "Recupera l'elenco completo dei generi musicali")
    public ResponseEntity<List<Genre>> getAllGenres() {
        return ResponseEntity.ok(genreService.getAllGenres());
    }

    @GetMapping(value = "/export/csv", produces = "text/csv")
    @Operation(summary = "Esporta i generi e i relativi colori in formato CSV")
    public ResponseEntity<byte[]> exportCsv() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=genres.csv")
                .body(csvService.writeGenresCsv(genreService.getAllGenres()));
    }

    @PostMapping(value = "/import/csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Importa generi e colori da CSV, aggiornando quelli esistenti")
    public List<Genre> importCsv(@RequestParam("file") MultipartFile file) {
        return genreService.importGenres(csvService.parseGenresCsv(file));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Aggiorna il nome e il colore di un genere")
    public ResponseEntity<Genre> updateGenre(@PathVariable Long id, @RequestBody Map<String, String> payload) {
        String name = payload.get("name");
        String color = payload.get("color");
        return ResponseEntity.ok(genreService.updateGenre(id, name, color));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Elimina un genere e riassegna gli album associati ad 'Altro'")
    public ResponseEntity<Void> deleteGenre(@PathVariable Long id) {
        genreService.deleteGenreWithFallback(id);
        return ResponseEntity.noContent().build();
    }
}