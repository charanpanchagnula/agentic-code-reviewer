package com.claudereview.agent;
import com.claudereview.config.Config;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;

public class RankerAgent {
    private static final String SYSTEM =
        "You are a senior engineering lead prioritizing code review findings. " +
        "Respond with ONLY a valid JSON array of the complete findings list, re-ordered. No markdown.";

    public static List<Finding> rank(List<Finding> findings, String diffSummary, Config cfg) {
        if (findings.isEmpty()) return findings;
        try {
            String template = Templates.load("ranker.md");
            var mapper = new ObjectMapper();
            String prompt = template
                .replace("{{FINDINGS}}", mapper.writeValueAsString(findings))
                .replace("{{DIFF_SUMMARY}}", diffSummary.length() > 4000
                    ? diffSummary.substring(0, 4000) : diffSummary);
            var resp = AnthropicClient.call(cfg.model(), cfg.maxTokensPerAgent(), SYSTEM, prompt);
            List<Finding> ranked = AnthropicClient.extractFindings(resp.text());
            if (ranked.size() >= findings.size()) return ranked;
        } catch (Exception ignored) {}
        return deterministicSort(findings);
    }

    public static List<Finding> deterministicSort(List<Finding> findings) {
        return findings.stream()
            .sorted(Comparator
                .<Finding, Integer>comparing(f -> f.severity() != null ? f.severity().score() : 0,
                    Comparator.reverseOrder())
                .thenComparing(Finding::confidence, Comparator.reverseOrder())
                .thenComparing(f -> f.file() != null ? f.file() : "")
                .thenComparingInt(Finding::line))
            .toList();
    }
}
