package org.example.nonprofit.infrai;

import org.example.nonprofit.config.LogShippingConfig;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class InfraiLogsClient {
    // Capability labels kept beside their exact REST routes: infrai.logs.ingest and infrai.logs.search.
    private static final String INGEST_PATH = "/v1/logs/ingest";
    private static final String SEARCH_PATH = "/v1/logs/search";
    private static final Pattern OK = Pattern.compile("\\\"ok\\\"\\s*:\\s*(true|false)");
    private static final Pattern CODE = Pattern.compile("\\\"code\\\"\\s*:\\s*\\\"([^\\\"]*)\\\"");
    private static final Pattern MESSAGE = Pattern.compile("\\\"message\\\"\\s*:\\s*\\\"([^\\\"]*)\\\"");

    private final LogShippingConfig config;
    private final HttpClient http;

    public InfraiLogsClient(LogShippingConfig config) {
        this(config, HttpClient.newBuilder().connectTimeout(config.requestTimeout()).build());
    }

    InfraiLogsClient(LogShippingConfig config, HttpClient http) {
        this.config = config;
        this.http = http;
    }

    public String ingest(Map<String, Object> entry, String idempotencyKey) {
        String body = "{\"entries\":[" + jsonObject(entry) + "],\"idempotency_key\":"
                + quote(idempotencyKey) + "}";
        return sendWithRetry("POST", config.baseUri().resolve(INGEST_PATH), body);
    }

    public String search(String query, int limit) {
        String params = "q=" + encode(query) + "&service=" + encode(config.service())
                + "&environment=" + encode(config.environment()) + "&limit=" + limit;
        return sendWithRetry("GET", config.baseUri().resolve(SEARCH_PATH + "?" + params), null);
    }

    private String sendWithRetry(String method, URI uri, String body) {
        for (int attempt = 1; attempt <= config.maxAttempts(); attempt++) {
            HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                    .timeout(config.requestTimeout())
                    .header("Authorization", "Bearer " + config.apiKey())
                    .header("Accept", "application/json");
            if (body == null) {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            } else {
                builder.header("Content-Type", "application/json")
                        .method(method, HttpRequest.BodyPublishers.ofString(body));
            }
            try {
                HttpResponse<String> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
                Envelope envelope = parseEnvelope(response.body(), response.statusCode());
                if (response.statusCode() == 429 && attempt < config.maxAttempts()) {
                    pause(retryDelay(response, attempt));
                    continue;
                }
                if (!envelope.ok()) {
                    throw new InfraiException(envelope.code(), envelope.message(), response.statusCode());
                }
                if (response.statusCode() >= 500) {
                    throw new IOException("Infrai transport status " + response.statusCode());
                }
                return response.body();
            } catch (IOException exception) {
                if (attempt == config.maxAttempts()) {
                    throw new IllegalStateException("Could not reach the logging service", exception);
                }
                pause(Duration.ofMillis(250L << (attempt - 1)));
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Log request interrupted", exception);
            }
        }
        throw new IllegalStateException("Retry loop ended unexpectedly");
    }

    private static Envelope parseEnvelope(String json, int statusCode) throws IOException {
        Matcher ok = OK.matcher(json);
        if (!ok.find()) {
            throw new IOException("Response did not contain an Infrai envelope (HTTP " + statusCode + ")");
        }
        if (Boolean.parseBoolean(ok.group(1))) {
            return new Envelope(true, "", "");
        }
        return new Envelope(false, match(CODE, json, "UNKNOWN"), match(MESSAGE, json, "Request rejected"));
    }

    private static String match(Pattern pattern, String json, String fallback) {
        Matcher matcher = pattern.matcher(json);
        return matcher.find() ? matcher.group(1) : fallback;
    }

    private static Duration retryDelay(HttpResponse<?> response, int attempt) {
        return response.headers().firstValue("Retry-After")
                .flatMap(value -> {
                    try { return java.util.Optional.of(Duration.ofSeconds(Long.parseLong(value))); }
                    catch (NumberFormatException ignored) { return java.util.Optional.empty(); }
                })
                .orElse(Duration.ofMillis(250L << (attempt - 1)));
    }

    private static void pause(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Retry wait interrupted", exception);
        }
    }

    private static String jsonObject(Map<String, Object> values) {
        StringBuilder json = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Object> field : values.entrySet()) {
            if (!first) json.append(',');
            first = false;
            json.append(quote(field.getKey())).append(':').append(jsonValue(field.getValue()));
        }
        return json.append('}').toString();
    }

    private static String jsonValue(Object value) {
        if (value instanceof Number || value instanceof Boolean) return value.toString();
        return quote(String.valueOf(value));
    }

    private static String quote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r") + "\"";
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private record Envelope(boolean ok, String code, String message) {}
}
