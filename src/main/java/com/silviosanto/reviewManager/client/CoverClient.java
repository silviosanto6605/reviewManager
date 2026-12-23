package com.silviosanto.reviewManager.client;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

/** Scarica le copertine per ricavarne il colore. Le immagini non vengono salvate. */
@Component
public class CoverClient {

    private static final int MAX_BYTES = 10 * 1024 * 1024;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    /** Vuoto se l'indirizzo non porta a un'immagine utilizzabile; IOException se il sito non è raggiungibile. */
    public Optional<byte[]> download(String url) throws IOException, InterruptedException {
        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(URI.create(url.trim()))
                    .timeout(Duration.ofSeconds(20))
                    .header("User-Agent", "Mozilla/5.0 (compatible; album-archive/1.0)")
                    .header("Accept", "image/jpeg,image/png,image/gif")
                    .build();
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream body = response.body()) {
            if (response.statusCode() != 200) return Optional.empty();
            byte[] bytes = body.readNBytes(MAX_BYTES + 1);
            return bytes.length > MAX_BYTES ? Optional.empty() : Optional.of(bytes);
        }
    }
}
