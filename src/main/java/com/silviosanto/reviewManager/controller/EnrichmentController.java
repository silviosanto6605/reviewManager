package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.dto.EnrichmentStatusDto;
import com.silviosanto.reviewManager.service.AlbumEnrichmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/enrichment")
@Tag(name = "Dati automatici", description = "Ricerca di date di uscita e colori delle copertine")
public class EnrichmentController {

    private final AlbumEnrichmentService enrichment;

    public EnrichmentController(AlbumEnrichmentService enrichment) {
        this.enrichment = enrichment;
    }

    @GetMapping
    @Operation(summary = "Avanzamento della ricerca")
    public EnrichmentStatusDto status() {
        return enrichment.status();
    }

    @PostMapping("/retry")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cerca di nuovo ciò che non è stato trovato")
    public void retry() {
        enrichment.retryMissing();
    }
}
