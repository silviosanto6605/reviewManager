package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.MatchDecision;
import com.silviosanto.reviewManager.model.SpotifyAlbum;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Cerca la recensione di un album Spotify. Le scelte dell'utente vincono sempre. */
public class AlbumMatcher {

    private static final double MIN_SIMILARITY = 0.85;

    /** review è valorizzata se l'abbinamento è certo; candidates se va confermato. */
    public record Match(Album review, List<Album> candidates) {
        static final Match NONE = new Match(null, List.of());
    }

    private record ReviewKeys(Album album, String plainTitle, String title, String looseTitle, String artist) {
    }

    private final List<ReviewKeys> reviews;

    public AlbumMatcher(List<Album> reviews) {
        this.reviews = reviews.stream()
                .map(album -> new ReviewKeys(album,
                        AlbumTitleNormalizer.normalize(album.getAlbumName()),
                        AlbumTitleNormalizer.titleKey(album.getAlbumName()),
                        AlbumTitleNormalizer.looseTitleKey(album.getAlbumName()),
                        AlbumTitleNormalizer.artistKey(album.getArtistName())))
                .toList();
    }

    public Match match(SpotifyAlbum album) {
        if (album.getMatchDecision() == MatchDecision.CONFIRMED && album.getConfirmedReview() != null) {
            return new Match(album.getConfirmedReview(), List.of());
        }

        String title = AlbumTitleNormalizer.titleKey(album.getAlbumName());
        String looseTitle = AlbumTitleNormalizer.looseTitleKey(album.getAlbumName());
        String allArtists = AlbumTitleNormalizer.artistKey(album.getArtistName());
        String primaryArtist = AlbumTitleNormalizer.artistKey(album.getPrimaryArtist());

        List<ReviewKeys> allowed = album.getExcludedReviews().isEmpty() ? reviews : reviews.stream()
                .filter(r -> !album.getExcludedReviews().contains(r.album().getId()))
                .toList();
        List<ReviewKeys> exact = allowed.stream()
                .filter(r -> r.title().equals(title))
                .filter(r -> r.artist().equals(allArtists) || r.artist().equals(primaryArtist))
                .toList();
        Match certain = resolveExact(exact, album);
        if (certain != null) return certain;

        // L'utente ha già detto che nessuna delle recensioni simili è questo album.
        if (album.getMatchDecision() == MatchDecision.REJECTED) return Match.NONE;
        if (!exact.isEmpty()) return new Match(null, exact.stream().map(ReviewKeys::album).toList());

        List<Album> doubtful = allowed.stream()
                .filter(r -> {
                    boolean sameArtist = r.artist().equals(allArtists) || r.artist().equals(primaryArtist);
                    return sameArtist
                            ? similarTitles(r.looseTitle(), looseTitle)
                            : r.title().equals(title) && overlappingArtists(r.artist(), allArtists);
                })
                .map(ReviewKeys::album)
                .toList();
        return doubtful.isEmpty() ? Match.NONE : new Match(null, doubtful);
    }

    /** Con più recensioni della stessa opera vince quella con il titolo identico, edizione compresa. */
    private Match resolveExact(List<ReviewKeys> exact, SpotifyAlbum album) {
        if (exact.size() == 1) return new Match(exact.getFirst().album(), List.of());

        String plainTitle = AlbumTitleNormalizer.normalize(album.getAlbumName());
        return exact.stream()
                .filter(r -> r.plainTitle().equals(plainTitle))
                // Tra doppioni identici, prima quello con un voto.
                .min(Comparator.comparing(r -> r.album().getMark() == null))
                .map(r -> new Match(r.album(), List.of()))
                .orElse(null);
    }

    private static boolean similarTitles(String a, String b) {
        if (a.equals(b)) return true;
        // "Vol. 1" e "Vol. 2", o "II" e "III", si somigliano ma sono dischi diversi.
        if (!sequenceNumbers(a).equals(sequenceNumbers(b))) return false;
        if (a.startsWith(b + " ") || b.startsWith(a + " ")) return true;
        int longest = Math.max(a.length(), b.length());
        return 1.0 - (double) editDistance(a, b) / longest >= MIN_SIMILARITY;
    }

    /** Numeri arabi e romani del titolo, esclusi gli anni. */
    private static Set<String> sequenceNumbers(String title) {
        return Arrays.stream(title.split(" "))
                .filter(word -> word.matches("\\d+|[ivx]{2,}|[vx]"))
                .filter(word -> !word.matches("(19|20)\\d{2}"))
                .collect(Collectors.toSet());
    }

    private static boolean overlappingArtists(String a, String b) {
        Set<String> first = new HashSet<>(Arrays.asList(a.split(" ")));
        Set<String> second = new HashSet<>(Arrays.asList(b.split(" ")));
        return first.containsAll(second) || second.containsAll(first);
    }

    /** Distanza di Levenshtein: quante lettere cambiare per passare da una parola all'altra. */
    private static int editDistance(String a, String b) {
        int[] previous = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) previous[j] = j;

        for (int i = 1; i <= a.length(); i++) {
            int[] current = new int[b.length() + 1];
            current[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int substitution = previous[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1);
                current[j] = Math.min(substitution, Math.min(previous[j], current[j - 1]) + 1);
            }
            previous = current;
        }
        return previous[b.length()];
    }
}
