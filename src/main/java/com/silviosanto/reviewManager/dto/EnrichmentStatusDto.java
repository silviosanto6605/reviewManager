package com.silviosanto.reviewManager.dto;

/** Avanzamento della ricerca automatica di date di uscita e colori delle copertine. */
public record EnrichmentStatusDto(
        long total,
        long withReleaseDate,
        long releaseNotFound,
        long releasePending,
        long colorPending,
        boolean enabled,
        boolean offline
) {
}
