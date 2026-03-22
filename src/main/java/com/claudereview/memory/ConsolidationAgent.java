package com.claudereview.memory;

import com.claudereview.agent.AnthropicClient;
import com.claudereview.config.Config;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;

public class ConsolidationAgent {
    private static final String SYSTEM =
        "You are analyzing code review history to find patterns. Respond with a JSON array of insight strings.";

    public static void consolidate(MemoryDb db, Config cfg) throws Exception {
        List<MemoryDb.FindingRecord> all = db.getFindingsForFiles(null);
        if (all.size() < 10) return; // not enough data

        String data = all.stream()
            .map(r -> "%s|%s|%s|%s".formatted(r.file(), r.severity(), r.category(), r.description()))
            .reduce("", (a, b) -> a + "\n" + b);

        String prompt = "Analyze these code review findings and identify non-obvious patterns. " +
            "Return a JSON array of plain-English insight strings.\n\nFindings:\n" + data;

        var resp = AnthropicClient.call(cfg.model(), 2000, SYSTEM, prompt);
        var mapper = new ObjectMapper();
        try {
            List<String> insights = mapper.readValue(
                resp.text(), mapper.getTypeFactory().constructCollectionType(List.class, String.class));
            for (String insight : insights) {
                db.insertConsolidation(insight, "[]");
            }
        } catch (Exception ignored) {}
    }
}
