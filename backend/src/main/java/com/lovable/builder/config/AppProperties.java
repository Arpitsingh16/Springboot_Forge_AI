package com.lovable.builder.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Arrays;
import java.util.List;

@Getter
@Setter
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Jwt jwt = new Jwt();
    private Cors cors = new Cors();
    private Storage storage = new Storage();
    private Billing billing = new Billing();
    private Ai ai = new Ai();
    private Preview preview = new Preview();

    @Getter
    @Setter
    public static class Jwt {
        private String secretKey;
        private String issuer = "lovable-builder-api";
        private long accessExpirationMs = 900_000L;
        private long refreshExpirationMs = 604_800_000L;
    }

    @Getter
    @Setter
    public static class Cors {
        private String allowedOrigins = "http://localhost:5173";

        public List<String> allowedOriginList() {
            return Arrays.stream(allowedOrigins.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
        }
    }

    @Getter
    @Setter
    public static class Storage {
        private String provider = "local";
        private String localRoot = "./data/project-files";
        private long maxFileSizeBytes = 2_097_152L;
        private String minioEndpoint = "";
        private String minioAccessKey = "";
        private String minioSecretKey = "";
        private String minioBucket = "";
    }

    @Getter
    @Setter
    public static class Billing {
        private String provider = "mock";
        private String stripeSecretKey = "";
        private String stripeWebhookSecret = "";
        private String successUrl = "http://localhost:5173/billing?status=success";
        private String cancelUrl = "http://localhost:5173/billing?status=cancel";
        private String portalReturnUrl = "http://localhost:5173/billing";
    }

    @Getter
    @Setter
    public static class Ai {
        private String provider = "mock";
        private String apiKey = "";
        private String baseUrl = "";
        private String model = "mock-builder-v1";
    }

    @Getter
    @Setter
    public static class Preview {
        private String provider = "sandbox";
        private String baseUrl = "http://localhost:8080/api/projects";
    }
}
