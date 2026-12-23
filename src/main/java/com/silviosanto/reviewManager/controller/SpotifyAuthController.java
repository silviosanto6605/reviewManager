package com.silviosanto.reviewManager.controller;

import com.silviosanto.reviewManager.config.SpotifyProperties;
import com.silviosanto.reviewManager.dto.SpotifyStatusDto;
import com.silviosanto.reviewManager.exception.ExternalServiceException;
import com.silviosanto.reviewManager.service.SpotifyAuthService;
import com.silviosanto.reviewManager.service.SpotifySyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

@RestController
@Tag(name = "Spotify", description = "Collegamento all'account Spotify")
public class SpotifyAuthController {

    private static final Logger log = LoggerFactory.getLogger(SpotifyAuthController.class);
    static final String STATE_ATTRIBUTE = "spotifyOAuthState";

    private final SpotifyAuthService authService;
    private final SpotifySyncService syncService;
    private final SpotifyProperties properties;
    private final SecureRandom random = new SecureRandom();

    public SpotifyAuthController(SpotifyAuthService authService, SpotifySyncService syncService,
                                 SpotifyProperties properties) {
        this.authService = authService;
        this.syncService = syncService;
        this.properties = properties;
    }

    @GetMapping("/api/spotify/status")
    @Operation(summary = "Stato del collegamento a Spotify")
    public SpotifyStatusDto status() {
        return authService.status();
    }

    @GetMapping("/api/spotify/login")
    @Operation(summary = "Avvia il login su Spotify")
    public ResponseEntity<Void> login(HttpServletRequest request, HttpSession session) {
        if (!authService.isConfigured()) return backToApp("not-configured");
        // Il cookie di sessione vale per un solo host: partendo da localhost il callback su 127.0.0.1 lo perderebbe.
        URI redirectUri = URI.create(properties.redirectUri());
        if (!redirectUri.getHost().equals(request.getServerName()) || redirectUri.getPort() != request.getServerPort()) {
            return backToApp("wrong-host");
        }

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        session.setAttribute(STATE_ATTRIBUTE, state);
        return redirect(authService.authorizationUri(state));
    }

    @GetMapping("/callback")
    @Operation(summary = "Ritorno dal login Spotify")
    public ResponseEntity<Void> callback(@RequestParam(required = false) String code,
                                         @RequestParam(required = false) String state,
                                         HttpSession session) {
        // "state" dimostra che il login è partito da questa sessione. Vale una volta sola.
        String expected = (String) session.getAttribute(STATE_ATTRIBUTE);
        session.removeAttribute(STATE_ATTRIBUTE);
        if (expected == null || state == null || !MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), state.getBytes(StandardCharsets.UTF_8))) {
            return backToApp("invalid-state");
        }
        if (code == null || code.isBlank()) return backToApp("denied");

        try {
            authService.completeLogin(code);
            syncService.refreshProfile();
            return backToApp("connected");
        } catch (ExternalServiceException e) {
            log.warn("Login Spotify non riuscito: {}", e.getMessage());
            return backToApp("error");
        }
    }

    @DeleteMapping("/api/spotify/connection")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Scollega Spotify e cancella i dati importati")
    public void disconnect() {
        syncService.disconnect();
    }

    private ResponseEntity<Void> backToApp(String outcome) {
        return redirect(URI.create("/?spotify=" + outcome));
    }

    private ResponseEntity<Void> redirect(URI location) {
        return ResponseEntity.status(HttpStatus.FOUND).location(location).build();
    }
}
