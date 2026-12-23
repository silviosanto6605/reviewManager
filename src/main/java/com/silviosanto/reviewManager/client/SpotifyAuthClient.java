package com.silviosanto.reviewManager.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.silviosanto.reviewManager.config.SpotifyProperties;
import com.silviosanto.reviewManager.exception.ExternalServiceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/** Scambio e rinnovo dei token con accounts.spotify.com. Non registra mai token nei log. */
@Component
public class SpotifyAuthClient {

    public record TokenResponse(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("refresh_token") String refreshToken,
            @JsonProperty("expires_in") long expiresIn,
            String scope
    ) {
    }

    /** Il codice o il refresh token non valgono più: serve un nuovo login. */
    public static class InvalidGrantException extends RuntimeException {
    }

    private record TokenError(String error) {
    }

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final SpotifyProperties properties;

    public SpotifyAuthClient(RestClient restClient, ObjectMapper objectMapper, SpotifyProperties properties) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    public TokenResponse exchangeCode(String code) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", properties.redirectUri());
        return requestToken(form);
    }

    public TokenResponse refresh(String refreshToken) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", refreshToken);
        return requestToken(form);
    }

    private TokenResponse requestToken(MultiValueMap<String, String> form) {
        try {
            ResponseEntity<byte[]> response = restClient.post()
                    .uri(properties.accountsUrl() + "/api/token")
                    .headers(headers -> headers.setBasicAuth(properties.clientId(), properties.clientSecret()))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .toEntity(byte[].class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                TokenResponse token = objectMapper.readValue(response.getBody(), TokenResponse.class);
                if (token.accessToken() != null) return token;
            }
            throw toException(response);
        } catch (RestClientException | JacksonException e) {
            throw unavailable(e);
        }
    }

    private RuntimeException toException(ResponseEntity<byte[]> response) {
        String error = null;
        if (response.getStatusCode().is4xxClientError() && response.getBody() != null) {
            error = objectMapper.readValue(response.getBody(), TokenError.class).error();
        }
        if ("invalid_grant".equals(error)) return new InvalidGrantException();
        if ("invalid_client".equals(error)) {
            return new ExternalServiceException(HttpStatus.BAD_GATEWAY,
                    "Spotify non riconosce l'app: controlla SPOTIFY_CLIENT_ID e SPOTIFY_CLIENT_SECRET.");
        }
        return unavailable(null);
    }

    private ExternalServiceException unavailable(Throwable cause) {
        return new ExternalServiceException(HttpStatus.BAD_GATEWAY,
                "Accesso a Spotify non riuscito, riprova tra poco.", cause);
    }
}
