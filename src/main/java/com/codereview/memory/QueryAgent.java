package com.codereview.memory;

import java.util.List;

/**
 * Retrieves relevant past findings and cross-PR insights from the memory database to
 * augment finder agent prompts.
 */
public class QueryAgent {
    /**
     * Builds a memory context string from past findings for the given files and recent
     * consolidation insights.
     *
     * @param db    the memory database to query
     * @param files the file paths being reviewed in the current run
     * @return a formatted context string ready for injection into a prompt, or an empty
     *         string if no relevant history exists
     * @throws Exception on database read errors
     */
    public static String query(MemoryDb db, List<String> files) throws Exception {
        List<MemoryDb.FindingRecord> records = db.getFindingsForFiles(files);
        List<String> consolidations = db.getRecentConsolidations(5);
        if (records.isEmpty() && consolidations.isEmpty()) return "";

        var sb = new StringBuilder();
        sb.append("""
            ## Memory Context — Past findings for these files
            INSTRUCTIONS: Use this context to improve your review quality.
            - DO NOT re-report findings already listed here unless the same pattern appears on a NEW line of code.
            - DO raise your confidence score if you find a NEW instance of a category already flagged below.
            - Patterns listed under Cross-PR Patterns indicate systemic issues — flag any recurrence immediately.

            """);
        sb.append("### Known findings\n");
        for (var r : records)
            sb.append("- [%s/%s] %s:%d — %s\n".formatted(r.severity(), r.category(), r.file(), r.line(), r.description()));
        if (!consolidations.isEmpty()) {
            sb.append("\n### Cross-PR Patterns\n");
            consolidations.forEach(c -> sb.append("- ").append(c).append("\n"));
        }
        sb.append("\n");
        return sb.toString();
    }
}
