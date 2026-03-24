package com.codereview.memory;

import com.codereview.config.Config;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import java.util.List;

/**
 * AI agent that analyses accumulated findings and generates cross-PR insight strings
 * stored in the memory database.
 *
 * <p>Consolidation is skipped when the database contains fewer than
 * {@value #THRESHOLD} findings.
 */
public class ConsolidationAgent {
    private static final String SYSTEM =
        "You are analyzing code review history to find patterns. Respond with a JSON array of insight strings.";
    private static final int THRESHOLD = 5;

    /**
     * Generates and persists pattern insights from all stored findings.
     *
     * <p>No-ops if the database has fewer than {@value #THRESHOLD} findings.
     *
     * @param db    the memory database to read from and write insights to
     * @param cfg   review configuration (unused directly; reserved for future use)
     * @param model the LLM used to identify patterns
     * @throws Exception on LLM or database errors
     */
    public static void consolidate(MemoryDb db, Config cfg, ChatLanguageModel model) throws Exception {
        List<MemoryDb.FindingRecord> all = db.getFindingsForFiles(null);
        if (all.size() < THRESHOLD) return;

        String data = all.stream()
                .map(r -> "%s|%s|%s|%s".formatted(r.file(), r.severity(), r.category(), r.description()))
                .reduce("", (a, b) -> a + "\n" + b);
        String prompt = "Analyze these code review findings and identify non-obvious patterns. " +
                "Return a JSON array of plain-English insight strings.\n\nFindings:\n" + data;

        String raw = model.generate(SystemMessage.from(SYSTEM), UserMessage.from(prompt))
                .content().text().trim().replaceAll("(?s)^```[a-zA-Z]*\\n?", "").replaceAll("```$", "").trim();
        var mapper = new ObjectMapper();
        try {
            List<String> insights = mapper.readValue(
                    raw, mapper.getTypeFactory().constructCollectionType(List.class, String.class));
            for (String insight : insights) db.insertConsolidation(insight, "[]");
        } catch (Exception e) {
            System.err.println("[agentic-code-reviewer] ConsolidationAgent: failed to parse insights — " + e.getMessage());
        }
    }
}
