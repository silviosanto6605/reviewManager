package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.client.ListenedAlbum;

import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Somma gli ascolti stats.fm di tutte le edizioni di un album, senza contarne una due volte. */
public class ListeningCounter {

    private final Map<String, Set<ListenedAlbum>> bySpotifyId = new HashMap<>();
    private final Map<String, Set<ListenedAlbum>> byKey = new HashMap<>();

    public ListeningCounter(List<ListenedAlbum> listened) {
        for (ListenedAlbum album : listened) {
            for (String spotifyId : album.spotifyIds()) {
                bySpotifyId.computeIfAbsent(spotifyId, k -> new HashSet<>()).add(album);
            }
            byKey.computeIfAbsent(key(album.name(), album.primaryArtist()), k -> new HashSet<>()).add(album);
        }
    }

    public int countStreams(String spotifyId, String title, String primaryArtist) {
        Set<ListenedAlbum> editions = new HashSet<>(bySpotifyId.getOrDefault(spotifyId, Set.of()));
        editions.addAll(byKey.getOrDefault(key(title, primaryArtist), Set.of()));
        return editions.stream().mapToInt(ListenedAlbum::streams).sum();
    }

    private static String key(String title, String artist) {
        return AlbumTitleNormalizer.artistKey(artist) + ":::" + AlbumTitleNormalizer.titleKey(title);
    }
}
