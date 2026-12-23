package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.model.PhysicalCopy;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Supporti posseduti scritti come testo, per il CSV: "Vinyl [Ristampa 2016] | CD".
 * Un solo supporto senza edizione resta "Vinyl", come nei file delle versioni precedenti.
 */
public final class PhysicalCopies {

    public static final String NOT_OWNED = "Non Posseduto";
    private static final int MAX_FORMAT = 20;
    private static final int MAX_EDITION = 120;

    private PhysicalCopies() {
    }

    public static List<PhysicalCopy> parse(String text) {
        if (text == null || text.isBlank() || text.trim().equalsIgnoreCase(NOT_OWNED)) return List.of();
        return Arrays.stream(text.split("\\|")).map(String::trim).filter(part -> !part.isEmpty()).map(part -> {
            int bracket = part.indexOf('[');
            if (bracket < 0) return clean(part, null);
            return clean(part.substring(0, bracket), part.substring(bracket + 1).replaceFirst("]$", ""));
        }).toList();
    }

    public static String toText(List<PhysicalCopy> copies) {
        if (copies.isEmpty()) return NOT_OWNED;
        return copies.stream().map(copy -> copy.format() + (copy.edition() == null ? "" : " [" + copy.edition() + "]"))
                .collect(Collectors.joining(" | "));
    }

    /** Solo i tipi, senza ripetizioni: "Vinyl | CD". */
    public static String summary(List<PhysicalCopy> copies) {
        if (copies.isEmpty()) return NOT_OWNED;
        return copies.stream().map(PhysicalCopy::format).distinct().collect(Collectors.joining(" | "));
    }

    public static PhysicalCopy clean(String format, String edition) {
        String name = format == null ? "" : format.trim();
        if (name.isEmpty() || name.length() > MAX_FORMAT || name.matches(".*[|\\[\\]].*")) {
            throw new IllegalArgumentException("Tipo di supporto non valido: " + name);
        }
        // I caratteri che nel CSV fanno da separatori vengono sostituiti con altri simili.
        String details = edition == null ? "" : edition.replaceAll("\\s+", " ").trim()
                .replace('[', '(').replace(']', ')').replace('|', '/');
        if (details.length() > MAX_EDITION) {
            throw new IllegalArgumentException("Edizione troppo lunga: massimo " + MAX_EDITION + " caratteri");
        }
        return new PhysicalCopy(standardName(name), details.isEmpty() ? null : details);
    }

    private static String standardName(String format) {
        return switch (format.toLowerCase(Locale.ROOT)) {
            case "vinyl", "vinile", "lp" -> "Vinyl";
            case "cd" -> "CD";
            case "cassette", "cassetta", "musicassetta" -> "Cassette";
            case "dvd", "blu-ray" -> "DVD";
            case "other", "altro" -> "Other";
            default -> format;
        };
    }
}
