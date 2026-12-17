package com.echo.workorder.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private Ai ai = new Ai();
    private String uploadDir = "uploads";
    private int sessionHours = 12;
    private String corsOrigins = "http://localhost:5173,http://127.0.0.1:5173";

    @Data
    public static class Ai {
        private String baseUrl = "http://127.0.0.1:8010";
        private int connectTimeoutMs = 3000;
        private int readTimeoutMs = 180000;
    }
}
