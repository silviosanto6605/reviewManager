package com.silviosanto.reviewManager.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Un supporto fisico posseduto. Lo stesso album può averne più di uno, anche dello stesso tipo. */
@Embeddable
public record PhysicalCopy(
        /** Vinyl, CD, Cassette, DVD oppure Other. */
        @Column(name = "format", length = 20, nullable = false)
        String format,

        /** Testo libero: "Ristampa 2016, 180 g". */
        @Column(name = "edition", length = 120)
        String edition
) {
}
