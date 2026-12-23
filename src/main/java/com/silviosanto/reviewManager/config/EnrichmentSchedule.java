package com.silviosanto.reviewManager.config;

import com.silviosanto.reviewManager.service.AlbumEnrichmentService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Ogni minuto controlla se ci sono album da completare: copre inserimenti, import e ritorno della rete. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "enrichment.enabled", matchIfMissing = true)
public class EnrichmentSchedule {

    private final AlbumEnrichmentService enrichment;

    public EnrichmentSchedule(AlbumEnrichmentService enrichment) {
        this.enrichment = enrichment;
    }

    @Scheduled(initialDelay = 10_000, fixedDelay = 60_000)
    void run() throws InterruptedException {
        enrichment.enrichPending();
    }
}
