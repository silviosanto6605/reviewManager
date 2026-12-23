package com.silviosanto.reviewManager.client;

import java.util.List;

/** complete è falso se la libreria è cambiata durante la lettura: in quel caso non si rimuove nulla. */
public record SpotifyLibrary(List<SpotifyLibraryAlbum> albums, boolean complete) {
}
