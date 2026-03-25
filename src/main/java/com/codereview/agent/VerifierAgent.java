package com.codereview.agent;

import com.codereview.config.Config;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import java.util.*;

/**
 * AI agent that cross-checks finder findings against the full diff to reject false positives.
 *
 * <p>Falls back to confidence-based deduplication if the LLM call fails or returns an
 * empty accepted list.
 */
public class VerifierAgent {
    private static final String SYSTEM =
        "You are a strict code review quality controller. " +
        "Respond with ONLY valid JSON in the exact shape requested. No markdown, no explanation.";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * Verifies findings by asking the LLM to accept or reject each one.
     *
     * @param findings the candidate findings to verify
     * @param diffText the full unified diff used as context
     * @param cfg      review configuration supplying the confidence threshold
     * @param model    the LLM to call
     * @return the accepted subset; falls back to {@link #fallback} if the call fails
     */
    public static List<Finding> verify(List<Finding> findings, String diffText,
                                        Config cfg, ChatLanguageModel model) {
        if (findings.isEmpty()) return findings;
        try {
            String prompt = Templates.load("verifier.md")
                    .replace("{{DIFF}}", diffText)
                    .replace("{{FINDINGS}}", MAPPER.writeValueAsString(findings))
                    .replace("{{CONFIDENCE_THRESHOLD}}", "%.2f".formatted(cfg.effectiveConfidenceThreshold()));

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

    /**
     * Fallback path: filters by configured confidence threshold and deduplicates.
     *
     * @param findings the unverified findings
     * @param cfg      review configuration
     * @return deduplicated findings at or above the confidence threshold
     */
    public static List<Finding> fallback(List<Finding> findings, Config cfg) {
        return deduplicate(findings.stream()
                .filter(f -> f.confidence() >= cfg.effectiveConfidenceThreshold())
                .toList());
    }

    /**
     * Removes duplicate findings with identical {@code file:line:severity} keys, keeping
     * the first occurrence.
     *
     * @param findings the list to deduplicate
     * @return a new list with duplicates removed
     */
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
