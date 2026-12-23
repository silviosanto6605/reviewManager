package com.silviosanto.reviewManager.service;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Date di uscita anche parziali: di molti dischi si conosce solo l'anno. Si salvano come
 * "1973", "1973-03" o "1973-03-28", che in ordine alfabetico sono anche in ordine di tempo.
 */
public final class ReleaseDates {

    private static final Pattern ISO = Pattern.compile("(\\d{4})(?:-(\\d{2})(?:-(\\d{2}))?)?");
    private static final Pattern ITALIAN = Pattern.compile("(?:(?:(\\d{1,2})/)?(\\d{1,2})/)?(\\d{4})");

    private ReleaseDates() {
    }

    /** Accetta sia il formato salvato sia "28/03/1973", "03/1973" e "1973". */
    public static String parse(String text) {
        String value = text.trim();
        Matcher iso = ISO.matcher(value);
        if (iso.matches()) return build(iso.group(1), iso.group(2), iso.group(3), text);
        Matcher italian = ITALIAN.matcher(value);
        if (italian.matches()) return build(italian.group(3), italian.group(2), italian.group(1), text);
        throw invalid(text);
    }

    public static String toItalian(String stored) {
        if (stored == null) return "";
        String[] parts = stored.split("-");
        StringBuilder result = new StringBuilder(parts[parts.length - 1]);
        for (int i = parts.length - 2; i >= 0; i--) result.append('/').append(parts[i]);
        return result.toString();
    }

    private static String build(String year, String month, String day, String original) {
        try {
            int y = Integer.parseInt(year);
            if (y < 1850 || y > LocalDate.now().getYear() + 1) throw invalid(original);
            if (month == null) return year;
            if (day == null) return YearMonth.of(y, Integer.parseInt(month)).toString();
            return LocalDate.of(y, Integer.parseInt(month), Integer.parseInt(day)).toString();
        } catch (DateTimeException e) {
            throw invalid(original);
        }
    }

    private static IllegalArgumentException invalid(String text) {
        return new IllegalArgumentException(
                "Data di uscita non valida: " + text + ". Usa 28/03/1973, 03/1973 oppure 1973.");
    }
}
