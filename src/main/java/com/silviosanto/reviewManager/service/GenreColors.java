package com.silviosanto.reviewManager.service;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Colori per i generi nuovi: ognuno ne riceve uno non ancora usato, così si distinguono nei grafici. */
final class GenreColors {

    private static final List<String> PALETTE = List.of(
            "#6366f1", "#f97316", "#14b8a6", "#e11d48", "#eab308", "#0ea5e9", "#22c55e", "#a855f7",
            "#b45309", "#ec4899", "#65a30d", "#1d4ed8", "#fb7185", "#0f766e", "#c084fc", "#7c2d12",
            "#38bdf8", "#be185d", "#a3e635", "#64748b", "#fcd34d", "#7e22ce", "#34d399", "#991b1b");

    private GenreColors() {
    }

    static String next(Collection<String> usedColors) {
        Set<String> used = usedColors.stream().filter(Objects::nonNull)
                .map(color -> color.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        for (String color : PALETTE) if (!used.contains(color)) return color;

        // Finita la tavolozza: l'angolo aureo dà tinte sempre ben distanziate tra loro.
        for (int i = used.size(); ; i++) {
            float hue = (float) (i * 0.618034 % 1);
            String color = "#%06x".formatted(java.awt.Color.HSBtoRGB(hue, 0.6f, 0.8f) & 0xffffff);
            if (!used.contains(color)) return color;
        }
    }
}
