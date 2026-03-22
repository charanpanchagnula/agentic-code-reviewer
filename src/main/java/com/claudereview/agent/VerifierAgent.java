package com.claudereview.agent;
import com.claudereview.config.Config;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;

public class VerifierAgent {
    private static final String SYSTEM =
        "You are a strict code review quality controller. " +
        "Respond with ONLY valid JSON in the exact shape requested. No markdown, no explanation.";

    public static List<Finding> verify(List<Finding> findings, String diffText, Config cfg) {
        if (findings.isEmpty()) return findings;
        try {
            String template = Templates.load("verifier.md");
            var mapper = new ObjectMapper();
            String prompt = template
                .replace("{{DIFF}}", diffText)
                .replace("{{FINDINGS}}", mapper.writeValueAsString(findings))
                .replace("{{CONFIDENCE_THRESHOLD}}", "%.2f".formatted(cfg.confidenceThreshold()));
            var resp = AnthropicClient.call(cfg.model(), cfg.maxTokensPerAgent() * 2, SYSTEM, prompt);
            var root = new ObjectMapper().readTree(resp.text());
            List<Finding> accepted = new ArrayList<>();
            if (root.has("accepted")) {
                for (var node : root.get("accepted")) {
                    try { accepted.add(mapper.treeToValue(node, Finding.class)); } catch (Exception ignored) {}
                }
            }
            return accepted.isEmpty() ? fallback(findings, cfg) : accepted;
        } catch (Exception e) {
            return fallback(findings, cfg);
        }
    }

    public static List<Finding> fallback(List<Finding> findings, Config cfg) {
        return deduplicate(findings.stream()
            .filter(f -> f.confidence() >= cfg.confidenceThreshold())
            .toList());
    }

    public static List<Finding> deduplicate(List<Finding> findings) {
        Set<String> seen = new HashSet<>();
        List<Finding> out = new ArrayList<>();
        for (Finding f : findings) {
            String key = f.file() + ":" + f.line() + ":" + f.severity();
            if (seen.add(key)) out.add(f);
        }
        return out;
    }
}
