package com.silviosanto.reviewManager.model;

/** Da dove viene la data di uscita di un album. Nessun valore: ancora da cercare. */
public enum ReleaseSource {
    MUSICBRAINZ,
    ITUNES,
    /** Trovata su iTunes mentre MusicBrainz non rispondeva: verrà ricontrollata. */
    ITUNES_TEMPORARY,
    /** Scritta dall'utente o importata da CSV: la ricerca automatica non la tocca. */
    MANUAL,
    NOT_FOUND
}
