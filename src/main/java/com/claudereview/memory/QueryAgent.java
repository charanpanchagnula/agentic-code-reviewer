package com.claudereview.memory;

import java.util.List;

public class QueryAgent {
    public static String query(MemoryDb db, List<String> files) throws Exception {
        List<MemoryDb.FindingRecord> records = db.getFindingsForFiles(files);
        List<String> consolidations = db.getRecentConsolidations(5);
        if (records.isEmpty() && consolidations.isEmpty()) return "";

        var sb = new StringBuilder("## Memory Context (past findings for these files)\n");
        for (var r : records)
            sb.append("- [%s] %s:%d — %s\n".formatted(r.severity(), r.file(), r.line(), r.description()));
        if (!consolidations.isEmpty()) {
            sb.append("\n## Cross-PR Patterns\n");
            consolidations.forEach(c -> sb.append("- ").append(c).append("\n"));
        }
        return sb.toString();
    }
}
