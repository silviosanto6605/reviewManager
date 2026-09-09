package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.model.Genre;
import com.silviosanto.reviewManager.service.GenreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/genres")
@Tag(name = "Genres", description = "API per la gestione dei generi musicali e dei relativi colori")
public class GenreController {

    private final GenreService genreService;

    public GenreController(GenreService genreService) {
        this.genreService = genreService;
    }

    @GetMapping
    @Operation(summary = "Recupera l'elenco completo dei generi musicali")
    public ResponseEntity<List<Genre>> getAllGenres() {
        return ResponseEntity.ok(genreService.getAllGenres());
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