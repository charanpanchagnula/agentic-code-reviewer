package com.codereview.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;

/**
 * Utility methods for parsing structured output from LLM responses.
 */
public class Parsers {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** Extract a JSON array of findings from raw LLM output, stripping markdown fences. */
    public static List<Finding> findings(String raw) throws Exception {
        raw = raw.strip();
        if (raw.contains("```json")) {
            raw = raw.substring(raw.indexOf("```json") + 7);
            raw = raw.substring(0, raw.lastIndexOf("```")).strip();
        } else if (raw.contains("```")) {
            raw = raw.substring(raw.indexOf("```") + 3);
            raw = raw.substring(0, raw.lastIndexOf("```")).strip();
        }
        int start = raw.indexOf('['), end = raw.lastIndexOf(']');
        if (start < 0 || end < start) return List.of();
        raw = raw.substring(start, end + 1);
        var nodes = MAPPER.readValue(raw, com.fasterxml.jackson.databind.JsonNode[].class);
        List<Finding> results = new ArrayList<>();
        for (var node : nodes) {
            try {
                results.add(MAPPER.treeToValue(node, Finding.class));
            } catch (Exception e) {
                System.err.println("[agentic-code-reviewer] Skipping invalid finding: " + e.getMessage());
            }
        }
        return results;
    }
}
