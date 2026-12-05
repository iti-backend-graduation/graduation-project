package com.bm.copilot.health;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/** Checks Gemini model availability through its non-generative model metadata endpoint. */
@Component("llmHealthIndicator")
public class LlmHealthIndicator implements HealthIndicator {

    private static final Logger log = LoggerFactory.getLogger(LlmHealthIndicator.class);
    private static final long CACHE_NANOS = Duration.ofSeconds(15).toNanos();
    private static final int TIMEOUT_MILLIS = 1500;

    private final String apiKey;
    private final String model;
    private volatile CachedHealth cached;

    public LlmHealthIndicator(@Value("${spring.ai.google.genai.api-key:}") String apiKey,
                              @Value("${spring.ai.google.genai.chat.options.model:gemini-3.5-flash-lite}") String model) {
        this.apiKey = apiKey;
        this.model = model;
    }

    @Override
    public Health health() {
        if (apiKey == null || apiKey.isBlank()) {
            return Health.down().build();
        }
        CachedHealth current = cached;
        long now = System.nanoTime();
        if (current != null && now - current.checkedAtNanos() < CACHE_NANOS) {
            return current.health();
        }
        synchronized (this) {
            current = cached;
            now = System.nanoTime();
            if (current != null && now - current.checkedAtNanos() < CACHE_NANOS) {
                return current.health();
            }
            Health result = probeGemini();
            cached = new CachedHealth(System.nanoTime(), result);
            return result;
        }
    }

    private Health probeGemini() {
        HttpURLConnection connection = null;
        try {
            String encodedModel = URLEncoder.encode(model, StandardCharsets.UTF_8);
            String encodedKey = URLEncoder.encode(apiKey, StandardCharsets.UTF_8);
            URI uri = URI.create("https://generativelanguage.googleapis.com/v1beta/models/"
                    + encodedModel + "?key=" + encodedKey);
            connection = (HttpURLConnection) uri.toURL().openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(TIMEOUT_MILLIS);
            connection.setReadTimeout(TIMEOUT_MILLIS);
            int status = connection.getResponseCode();
            return status >= 200 && status < 300 ? Health.up().build() : Health.down().build();
        } catch (IOException | IllegalArgumentException exception) {
            log.warn("Gemini health probe failed: errorType={}", exception.getClass().getSimpleName());
            return Health.down().build();
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private record CachedHealth(long checkedAtNanos, Health health) {
    }
}
