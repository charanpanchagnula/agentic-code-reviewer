package com.codereview.agent;

import com.codereview.config.Config;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import java.util.*;
import java.util.Set;

/**
 * AI agent that scans a diff for issues within a single {@link FocusArea}.
 *
 * <p>Each agent instance is driven by a focus-specific prompt template and calls the
 * configured LLM to produce a JSON array of {@link Finding} objects.
 */
public class FinderAgent {
    private static final String SYSTEM = """
        You are a code review expert. Respond with ONLY a valid JSON array.
        No markdown fences, no explanation. Just raw JSON. If no issues: []""";

    /**
     * Runs the finder agent for the specified focus area and returns validated findings.
     *
     * @param focus         the review category this agent is responsible for
     * @param diffText      the raw unified diff to analyse
     * @param memoryContext optional context string prepended to the prompt (may be empty)
     * @param knownKeys     set of {@code "file:line:category"} keys already reported; matching
     *                      findings are suppressed
     * @param cfg           review configuration
     * @param model         the LLM to call
     * @return list of validated, non-duplicate findings
     * @throws Exception if the LLM call or JSON parsing fails
     */
    public static List<Finding> run(FocusArea focus, String diffText,
                                     String memoryContext, Set<String> knownKeys,
                                     Config cfg, ChatLanguageModel model) throws Exception {
        String prompt = Templates.load(focus)
                .replace("{{DIFF}}", truncate(diffText, cfg.maxTokensPerAgent() * 4 * 60 / 100));
        if (memoryContext != null && !memoryContext.isBlank())
            prompt = memoryContext + "\n\n" + prompt;

        String raw = model.generate(SystemMessage.from(SYSTEM), UserMessage.from(prompt))
                .content().text();
        List<Finding> validated = filterAndValidate(Parsers.findings(raw));
        return filterKnown(validated, knownKeys);
    }

    /**
     * Removes findings whose {@code file:line:category} key already appears in
     * {@code knownKeys}.
     *
     * @param findings  the candidate findings
     * @param knownKeys set of already-reported keys; may be {@code null} or empty
     * @return findings that are not in {@code knownKeys}
     */
    public static List<Finding> filterKnown(List<Finding> findings, Set<String> knownKeys) {
        if (knownKeys == null || knownKeys.isEmpty()) return findings;
        return findings.stream()
            .filter(f -> {
                String cat = f.category() != null ? f.category().getValue() : "logic";
                return !knownKeys.contains(f.file() + ":" + f.line() + ":" + cat);
            })
            .toList();
    }

    /**
     * Filters out structurally invalid findings and those below the minimum confidence
     * threshold.
     *
     * @param raw the unfiltered list parsed from LLM output
     * @return findings that have a non-null file and description, and confidence ≥ 0.4
     */
    public static List<Finding> filterAndValidate(List<Finding> raw) {
        List<Finding> out = new ArrayList<>();
        for (Finding f : raw) {
            if (f.file() == null || f.description() == null) continue;
            if (f.confidence() < 0.4) continue;
            out.add(f);
        }
        return out;
    }

    private static String truncate(String text, int maxChars) {
        if (text.length() <= maxChars) return text;
        StringBuilder sb = new StringBuilder();
        for (String line : text.split("\n", -1)) {
            if (sb.length() + line.length() > maxChars) {
                sb.append("\n// [DIFF TRUNCATED]"); break;
            }
            sb.append(line).append("\n");
        }
        return sb.toString();
    }
}
