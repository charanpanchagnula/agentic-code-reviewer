package com.codereview.agent;

import com.codereview.config.Config;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import java.util.*;

/**
 * AI agent that re-orders verified findings by importance.
 *
 * <p>Uses the LLM to produce a priority-sorted list; falls back to
 * {@link #deterministicSort} if the call fails or returns an incomplete list.
 */
public class RankerAgent {
    private static final String SYSTEM =
        "You are a senior engineering lead prioritizing code review findings. " +
        "Respond with ONLY a valid JSON array of the complete findings list, re-ordered. No markdown.";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * Ranks findings using the LLM, falling back to {@link #deterministicSort} on failure.
     *
     * @param findings    the verified findings to rank
     * @param diffSummary the full diff text (truncated to 4 000 chars) used as context
     * @param cfg         review configuration
     * @param model       the LLM to call
     * @return the findings in priority order
     */
    public static List<Finding> rank(List<Finding> findings, String diffSummary,
                                      Config cfg, ChatLanguageModel model) {
        if (findings.isEmpty()) return findings;
        try {
            String prompt = Templates.load("ranker.md")
                    .replace("{{FINDINGS}}", MAPPER.writeValueAsString(findings))
                    .replace("{{DIFF_SUMMARY}}", diffSummary.length() > 4000
                            ? diffSummary.substring(0, 4000) : diffSummary);

            String raw = model.generate(SystemMessage.from(SYSTEM), UserMessage.from(prompt))
                    .content().text();
            List<Finding> ranked = Parsers.findings(raw);
            if (ranked.size() >= findings.size()) return ranked;
        } catch (Exception ignored) {}
        return deterministicSort(findings);
    }

    /**
     * Sorts findings deterministically by severity score (descending), confidence
     * (descending), file path, then line number.
     *
     * @param findings the findings to sort
     * @return a new sorted list
     */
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
