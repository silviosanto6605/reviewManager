package com.silviosanto.reviewManager.client;

/** Disco trovato in un catalogo online. rank: 0 per un album vero e proprio, valori più alti per singoli, live e raccolte. */
public record ReleaseCandidate(String title, String artist, String date, int rank) {
}
