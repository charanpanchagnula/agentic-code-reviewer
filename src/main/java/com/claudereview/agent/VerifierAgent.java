package com.claudereview.agent;

import com.claudereview.config.Config;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import java.util.*;

public class VerifierAgent {
    private static final String SYSTEM =
        "You are a strict code review quality controller. " +
        "Respond with ONLY valid JSON in the exact shape requested. No markdown, no explanation.";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static List<Finding> verify(List<Finding> findings, String diffText,
                                        Config cfg, ChatLanguageModel model) {
        if (findings.isEmpty()) return findings;
        try {
            String prompt = Templates.load("verifier.md")
                    .replace("{{DIFF}}", diffText)
                    .replace("{{FINDINGS}}", MAPPER.writeValueAsString(findings))
                    .replace("{{CONFIDENCE_THRESHOLD}}", "%.2f".formatted(cfg.confidenceThreshold()));

            String raw = model.generate(SystemMessage.from(SYSTEM), UserMessage.from(prompt))
                    .content().text();
            var root = MAPPER.readTree(raw);
            List<Finding> accepted = new ArrayList<>();
            if (root.has("accepted")) {
                for (var node : root.get("accepted")) {
                    try { accepted.add(MAPPER.treeToValue(node, Finding.class)); } catch (Exception ignored) {}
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
