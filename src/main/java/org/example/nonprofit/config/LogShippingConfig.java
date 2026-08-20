package org.example.nonprofit.config;

import java.net.URI;
import java.time.Duration;
import java.util.Map;

public record LogShippingConfig(URI baseUri, String apiKey, String service, String environment,
                                Duration requestTimeout, int maxAttempts) {
    public static LogShippingConfig fromEnvironment(Map<String, String> environment) {
        String key = required(environment, "INFRAI_API_KEY");
        String service = environment.getOrDefault("LOG_SERVICE", "nonprofit-jobs");
        String stage = environment.getOrDefault("APP_ENV", "development");
        return new LogShippingConfig(URI.create("https://api.infrai.cc"), key, service, stage,
                Duration.ofSeconds(20), 4);
    }

    private static String required(Map<String, String> environment, String name) {
        String value = environment.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Set " + name + " before running the example");
        }
        return value;
    }
}
