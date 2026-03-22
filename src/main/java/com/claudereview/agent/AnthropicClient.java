package com.claudereview.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.ArrayList;

public class AnthropicClient {
    private static final String API_URL = "https://api.anthropic.com/v1/messages";
    private static final String API_VERSION = "2023-06-01";
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(30))
        .build();

    public record Response(String text, TokenUsage usage) {}

    public static Response call(String model, int maxTokens, String system, String user)
            throws Exception {
        String apiKey = System.getenv("ANTHROPIC_API_KEY");
        if (apiKey == null) throw new IllegalStateException("ANTHROPIC_API_KEY not set");

        var body = MAPPER.writeValueAsString(Map.of(
            "model", model,
            "max_tokens", maxTokens,
            "system", system,
            "messages", List.of(Map.of("role", "user", "content", user))
        ));

        Exception lastErr = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            if (attempt > 0) Thread.sleep(attempt * 2000L);
            try {
                var req = HttpRequest.newBuilder(URI.create(API_URL))
                    .header("Content-Type", "application/json")
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", API_VERSION)
                    .timeout(Duration.ofSeconds(120))
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

                var resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                var json = MAPPER.readTree(resp.body());

                if (json.has("error")) {
                    String msg = json.path("error").path("message").asText();
                    boolean retryable = msg.contains("overloaded") || resp.statusCode() >= 500;
                    if (retryable) { lastErr = new RuntimeException("API: " + msg); continue; }
                    throw new RuntimeException("API error: " + msg);
                }

                var contentArray = json.path("content");
                if (contentArray.isEmpty() || contentArray.get(0) == null) {
                    throw new RuntimeException("Unexpected API response: no content block. Body: " + resp.body());
                }
                String text = contentArray.get(0).path("text").asText();
                var usage = new TokenUsage(
                    json.path("usage").path("input_tokens").asInt(),
                    json.path("usage").path("output_tokens").asInt(),
                    model
                );
                return new Response(text, usage);
            } catch (Exception e) {
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
                lastErr = e;
            }
        }
        throw lastErr != null ? lastErr : new RuntimeException("API call failed");
    }

    /** Extract a JSON array of findings from raw LLM output, stripping markdown fences. */
    public static List<Finding> extractFindings(String raw) throws Exception {
        raw = raw.strip();
        // Strip ```json ... ``` or ``` ... ```
        if (raw.contains("```json")) {
            raw = raw.substring(raw.indexOf("```json") + 7);
            raw = raw.substring(0, raw.lastIndexOf("```")).strip();
        } else if (raw.contains("```")) {
            raw = raw.substring(raw.indexOf("```") + 3);
            raw = raw.substring(0, raw.lastIndexOf("```")).strip();
        }
        // Find first [ ... last ]
        int start = raw.indexOf('['), end = raw.lastIndexOf(']');
        if (start < 0 || end < start) return List.of();
        raw = raw.substring(start, end + 1);
        var nodes = MAPPER.readValue(raw, com.fasterxml.jackson.databind.JsonNode[].class);
        List<Finding> results = new ArrayList<>();
        for (var node : nodes) {
            try {
                results.add(MAPPER.treeToValue(node, Finding.class));
            } catch (Exception e) {
                System.err.println("[claude-review] Skipping finding with invalid fields: " + e.getMessage());
            }
        }
        return results;
    }
}
