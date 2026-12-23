package com.silviosanto.reviewManager.service;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Riduce titoli e artisti a chiavi confrontabili. Solo funzioni pure. */
public final class AlbumTitleNormalizer {

    /** Stesso disco in un'altra edizione: si può togliere. */
    private static final Pattern EDITION = Pattern.compile(
            "\\b(deluxe|expanded|remaster(ed)?|anniversary|bonus|edition|reissue|explicit|mono|stereo)\\b",
            Pattern.CASE_INSENSITIVE);

    /** Registrazione diversa: non si toglie mai in automatico. */
    private static final Pattern VARIANT = Pattern.compile(
            "\\b(live|remix(ed|es)?|demos?|acoustic|instrumentals?|unplugged|sessions?|re-?recorded|taylor.s version)\\b",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern BRACKETS = Pattern.compile("\\([^()]*\\)|\\[[^\\[\\]]*]");
    private static final Pattern DASH_SUFFIX = Pattern.compile("\\s[-–—]\\s[^-–—]*$");
    private static final Pattern TRAILING_EDITION = Pattern.compile(
            "( (super )?deluxe( edition| version)?| (\\d{4} )?remaster(ed)?( \\d{4})?)$");

    private static final Set<String> ARTIST_FILLERS = Set.of("the", "and", "feat", "ft", "featuring", "with");

    private AlbumTitleNormalizer() {
    }

    /** Minuscole, senza accenti né punteggiatura. Un titolo di soli simboli resta com'è. */
    public static String normalize(String text) {
        if (text == null) return "";
        String cleaned = Normalizer.normalize(text, Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replace("&", " and ")
                .replaceAll("['’‘`]", "")
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim();
        return cleaned.isEmpty() ? text.trim().toLowerCase(Locale.ROOT) : cleaned;
    }

    /** "Album (Deluxe Edition)" e "Album - 2011 Remaster" diventano "album"; "Album (Live)" resta distinto. */
    public static String titleKey(String title) {
        return stripSuffixes(title, false);
    }

    /** Come titleKey, ma toglie anche live, remix e simili: serve solo a proporre casi dubbi. */
    public static String looseTitleKey(String title) {
        return stripSuffixes(title, true);
    }

    /** Parole dell'artista in ordine alfabetico: "The Beatles" = "Beatles", "A & B" = "B, A". */
    public static String artistKey(String artist) {
        String normalized = normalize(artist);
        String key = Arrays.stream(normalized.split(" "))
                .filter(word -> !ARTIST_FILLERS.contains(word))
                .sorted()
                .collect(Collectors.joining(" "));
        return key.isEmpty() ? normalized : key;
    }

    /** Titolo ancora leggibile, senza "(Deluxe Edition)" e simili: serve per le ricerche online. */
    public static String withoutEdition(String title) {
        String stripped = dropSuffixes(title, false).trim();
        return stripped.isEmpty() ? title.trim() : stripped;
    }

    private static String dropSuffixes(String title, boolean alsoVariants) {
        String stripped = BRACKETS.matcher(title).replaceAll(match -> keepOrDrop(match, alsoVariants));
        return DASH_SUFFIX.matcher(stripped).replaceAll(match -> keepOrDrop(match, alsoVariants));
    }

    private static String stripSuffixes(String title, boolean alsoVariants) {
        if (title == null) return "";
        String stripped = dropSuffixes(title, alsoVariants);

        String normalized = normalize(stripped);
        String key = TRAILING_EDITION.matcher(normalized).replaceFirst("").trim();
        // Se non resta nulla, la parola faceva parte del titolo.
        return key.isEmpty() ? normalize(title) : key;
    }

    private static String keepOrDrop(MatchResult match, boolean alsoVariants) {
        String text = match.group();
        boolean variant = VARIANT.matcher(text).find();
        boolean drop = variant ? alsoVariants : EDITION.matcher(text).find();
        return drop ? " " : java.util.regex.Matcher.quoteReplacement(text);
    }
}
