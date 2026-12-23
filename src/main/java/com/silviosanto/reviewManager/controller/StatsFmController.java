package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.client.StatsFmClient;
import com.silviosanto.reviewManager.dto.StatsFmSummaryDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@RestController
@RequestMapping("/api/statsfm")
@Tag(name = "stats.fm", description = "Statistiche di ascolto dal profilo pubblico stats.fm")
public class StatsFmController {

    /** Per stats.fm "weeks" sono le ultime 4 settimane e "months" gli ultimi 6 mesi. */
    private static final Set<String> RANGES = Set.of("weeks", "months", "lifetime");

    private final StatsFmClient statsFmClient;

    public StatsFmController(StatsFmClient statsFmClient) {
        this.statsFmClient = statsFmClient;
    }

    @GetMapping
    @Operation(summary = "Ascolti totali, artisti e album più ascoltati in un periodo")
    public StatsFmSummaryDto summary(@RequestParam(defaultValue = "weeks") String range) {
        if (!RANGES.contains(range)) throw new IllegalArgumentException("Periodo non valido: " + range);
        return statsFmClient.fetchSummary(range);
    }
}
