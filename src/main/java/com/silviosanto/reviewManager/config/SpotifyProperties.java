package com.silviosanto.reviewManager.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "spotify")
public record SpotifyProperties(
        String clientId,
        String clientSecret,
        String redirectUri,
        String tokenKey,
        String accountsUrl,
        String apiUrl
) {
}
