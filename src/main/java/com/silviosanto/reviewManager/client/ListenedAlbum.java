package com.silviosanto.reviewManager.client;

import java.util.List;

/** Un album secondo stats.fm, con il numero di ascolti dei suoi brani. */
public record ListenedAlbum(long id, String name, String primaryArtist, List<String> spotifyIds, int streams) {
}
