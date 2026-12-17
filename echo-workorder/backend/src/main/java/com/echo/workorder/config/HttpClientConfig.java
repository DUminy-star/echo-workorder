package com.echo.workorder.config;

import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

@Configuration
public class HttpClientConfig {
    @Bean
    public RestTemplate aiRestTemplate(RestTemplateBuilder builder, AppProperties properties) {
        return builder
                .setConnectTimeout(Duration.ofMillis(properties.getAi().getConnectTimeoutMs()))
                .setReadTimeout(Duration.ofMillis(properties.getAi().getReadTimeoutMs()))
                .build();
    }
}
