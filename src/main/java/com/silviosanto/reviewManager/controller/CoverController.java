package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.client.CoverClient;
import com.silviosanto.reviewManager.repository.AlbumRepository;
import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.service.CoverImages;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.Duration;
import java.util.Optional;

@RestController
@RequestMapping("/api/albums")
@Tag(name = "Albums")
public class CoverController {

    private final AlbumRepository albums;
    private final CoverClient covers;

    public CoverController(AlbumRepository albums, CoverClient covers) {
        this.albums = albums;
        this.covers = covers;
    }

    /** Il server non salva nulla: la miniatura resta nella cache del browser, che la chiede una volta sola. */
    @GetMapping("/{id}/cover")
    @Operation(summary = "Miniatura della copertina, per le viste con molti album e per il PDF")
    public ResponseEntity<byte[]> thumbnail(@PathVariable Long id) throws InterruptedException {
        String url = albums.findById(id).map(Album::getUrlCover).orElse(null);
        if (url == null || url.isBlank()) return ResponseEntity.notFound().build();
        Optional<byte[]> image;
        try {
            image = covers.download(url).flatMap(CoverImages::thumbnail);
        } catch (IOException e) {
            image = Optional.empty();
        }
        return image.map(bytes -> ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG)
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePrivate()).body(bytes))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
