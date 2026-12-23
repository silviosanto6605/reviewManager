package com.silviosanto.reviewManager.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "statsfm")
public record StatsFmProperties(String user, String apiUrl, String timeZone) {
}
