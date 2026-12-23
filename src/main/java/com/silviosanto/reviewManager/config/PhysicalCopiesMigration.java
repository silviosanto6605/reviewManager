package com.silviosanto.reviewManager.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Le versioni precedenti salvavano un solo formato nell'album: al primo avvio diventa una copia.
 * Ripeterla non ha effetti, perché salta gli album che hanno già delle copie.
 */
@Component
public class PhysicalCopiesMigration implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    public PhysicalCopiesMigration(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        jdbc.update("""
                INSERT INTO album_copies (album_id, copy_order, format)
                SELECT a.id, 0, CASE WHEN LOWER(a.owned_format) LIKE 'vin%' THEN 'Vinyl' ELSE 'CD' END
                FROM albums a
                WHERE (LOWER(a.owned_format) LIKE 'vin%' OR LOWER(a.owned_format) = 'cd')
                  AND NOT EXISTS (SELECT 1 FROM album_copies c WHERE c.album_id = a.id)
                """);
    }
}
