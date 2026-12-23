package com.silviosanto.reviewManager.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Riepilogo degli ascolti stats.fm in un periodo. */
public record StatsFmSummaryDto(
        int streams,
        long hours,
        int tracks,
        int artists,
        int albums,
        List<TopItem> topArtists,
        List<TopItem> topAlbums,
        List<TopItem> topTracks,
        List<TopItem> topGenres,
        /** Ascolti per ora (0-23), giorno della settimana (1 = lunedì), mese (1-12) e anno. */
        Map<Integer, Integer> byHour,
        Map<Integer, Integer> byWeekday,
        Map<Integer, Integer> byMonth,
        Map<Integer, Integer> byYear,
        List<RecentTrack> recent
) {
    /** detail è l'artista per album e brani, nullo per artisti e generi. */
    public record TopItem(String name, String detail, int streams) {
    }

    public record RecentTrack(String name, String artist, String album, Instant endTime) {
    }
}
