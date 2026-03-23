package com.claudereview.agent;

import com.claudereview.config.Config;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import java.util.*;

public class RankerAgent {
    private static final String SYSTEM =
        "You are a senior engineering lead prioritizing code review findings. " +
        "Respond with ONLY a valid JSON array of the complete findings list, re-ordered. No markdown.";
    private static final ObjectMapper MAPPER = new ObjectMapper();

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
