package com.silviosanto.reviewManager.config;

import com.silviosanto.reviewManager.client.Sleeper;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
@EnableConfigurationProperties({SpotifyProperties.class, StatsFmProperties.class})
public class ExternalApiConfig {

    @Bean
    public RestClient externalRestClient() {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(30));
        // Gli errori HTTP li interpretano i singoli client, non RestClient.
        return RestClient.builder()
                .requestFactory(factory)
                .defaultStatusHandler(status -> true, (request, response) -> { })
                .build();
    }

    @Bean
    public Sleeper sleeper() {
        return Thread::sleep;
    }
}
