package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.client.SpotifyAuthClient;
import com.silviosanto.reviewManager.client.SpotifyAuthClient.InvalidGrantException;
import com.silviosanto.reviewManager.client.SpotifyAuthClient.TokenResponse;
import com.silviosanto.reviewManager.client.SpotifyProfile;
import com.silviosanto.reviewManager.config.SpotifyProperties;
import com.silviosanto.reviewManager.dto.SpotifyStatusDto;
import com.silviosanto.reviewManager.exception.ExternalServiceException;
import com.silviosanto.reviewManager.model.SpotifyConnection;
import com.silviosanto.reviewManager.repository.SpotifyConnectionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.time.Instant;

/** Login Spotify (Authorization Code) e access token sempre valido per chi chiama l'API. */
@Service
public class SpotifyAuthService {

    /** Scope minimo per leggere gli album salvati. */
    static final String SCOPE = "user-library-read";

    /** Durata del refresh token dal login: rinnovare l'access token non la prolunga. */
    static final Duration AUTHORIZATION_LIFETIME = Duration.ofDays(180);

    private final SpotifyAuthClient authClient;
    private final SpotifyConnectionRepository connectionRepository;
    private final TokenCipher tokenCipher;
    private final SpotifyProperties properties;

    // L'access token dura un'ora: resta solo in memoria.
    private String accessToken;
    private Instant accessTokenExpiry = Instant.EPOCH;

    public SpotifyAuthService(SpotifyAuthClient authClient, SpotifyConnectionRepository connectionRepository,
                              TokenCipher tokenCipher, SpotifyProperties properties) {
        this.authClient = authClient;
        this.connectionRepository = connectionRepository;
        this.tokenCipher = tokenCipher;
        this.properties = properties;
    }

    public boolean isConfigured() {
        return hasText(properties.clientId()) && hasText(properties.clientSecret())
                && hasText(properties.redirectUri()) && tokenCipher.isReady();
    }

    public SpotifyStatusDto status() {
        SpotifyConnection connection = findConnection();
        boolean connected = connection != null && connection.getEncryptedRefreshToken() != null;
        return new SpotifyStatusDto(
                isConfigured(),
                connected,
                isConfigured() ? URI.create(properties.redirectUri()).resolve("/").toString() : null,
                connected ? connection.getDisplayName() : null,
                connected ? connection.getAvatarUrl() : null,
                connected ? connection.getAuthorizedAt().plus(AUTHORIZATION_LIFETIME) : null,
                connection != null ? connection.getLastSyncAt() : null);
    }

    public URI authorizationUri(String state) {
        requireConfigured();
        return UriComponentsBuilder.fromUriString(properties.accountsUrl() + "/authorize")
                .queryParam("response_type", "code")
                .queryParam("client_id", "{clientId}")
                .queryParam("scope", "{scope}")
                .queryParam("redirect_uri", "{redirectUri}")
                .queryParam("state", "{state}")
                .encode()
                .buildAndExpand(properties.clientId(), SCOPE, properties.redirectUri(), state)
                .toUri();
    }

    public synchronized void completeLogin(String code) {
        requireConfigured();
        TokenResponse token;
        try {
            token = authClient.exchangeCode(code);
        } catch (InvalidGrantException e) {
            throw reconnectRequired();
        }
        if (token.refreshToken() == null) throw reconnectRequired();

        SpotifyConnection connection = findConnection();
        if (connection == null) connection = new SpotifyConnection();
        connection.setEncryptedRefreshToken(tokenCipher.encrypt(token.refreshToken()));
        connection.setScope(token.scope());
        connection.setAuthorizedAt(Instant.now());
        connectionRepository.save(connection);
        remember(token);
    }

    public synchronized String accessToken() {
        if (accessToken != null && Instant.now().isBefore(accessTokenExpiry)) return accessToken;

        requireConfigured();
        SpotifyConnection connection = findConnection();
        if (connection == null || connection.getEncryptedRefreshToken() == null) throw reconnectRequired();

        try {
            TokenResponse token = authClient.refresh(tokenCipher.decrypt(connection.getEncryptedRefreshToken()));
            // Spotify può sostituire il refresh token: il vecchio smette di funzionare.
            if (token.refreshToken() != null) {
                connection.setEncryptedRefreshToken(tokenCipher.encrypt(token.refreshToken()));
                connectionRepository.save(connection);
            }
            remember(token);
            return accessToken;
        } catch (InvalidGrantException | GeneralSecurityException e) {
            // Token scaduto o revocato, oppure chiave cambiata. Gli album e le scelte restano.
            connection.setEncryptedRefreshToken(null);
            connectionRepository.save(connection);
            throw reconnectRequired();
        }
    }

    public synchronized void forgetAccessToken() {
        accessToken = null;
        accessTokenExpiry = Instant.EPOCH;
    }

    public synchronized void deleteConnection() {
        connectionRepository.deleteAll();
        forgetAccessToken();
    }

    public void recordSync(Instant when) {
        SpotifyConnection connection = findConnection();
        if (connection == null) return;
        connection.setLastSyncAt(when);
        connectionRepository.save(connection);
    }

    public synchronized void recordProfile(SpotifyProfile profile) {
        SpotifyConnection connection = findConnection();
        if (connection == null) return;
        connection.setDisplayName(profile.displayName());
        connection.setAvatarUrl(profile.avatarUrl());
        connectionRepository.save(connection);
    }

    public ExternalServiceException reconnectRequired() {
        return new ExternalServiceException(HttpStatus.CONFLICT, "Il collegamento a Spotify non è attivo: ricollega l'account.");
    }

    private void remember(TokenResponse token) {
        accessToken = token.accessToken();
        accessTokenExpiry = Instant.now().plusSeconds(token.expiresIn() - 60);
    }

    private SpotifyConnection findConnection() {
        return connectionRepository.findById(SpotifyConnection.SINGLE_ID).orElse(null);
    }

    private void requireConfigured() {
        if (!isConfigured()) {
            throw new ExternalServiceException(HttpStatus.CONFLICT,
                    "Spotify non è configurato: completa le variabili SPOTIFY_* nel file .env.");
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
