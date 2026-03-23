package com.claudereview.memory;

import com.claudereview.agent.Finding;
import java.util.List;
import java.util.UUID;

public class IngestAgent {
    public static void ingest(MemoryDb db, List<Finding> findings, String prRef) throws Exception {
        for (Finding f : findings) {
            String category = f.category() != null ? f.category().getValue() : "logic";
            if (db.isDuplicate(f.file(), f.line(), category)) continue;
            db.insertFinding(new MemoryDb.FindingRecord(
                f.id() != null ? f.id() : UUID.randomUUID().toString(),
                f.file(), f.line(),
                f.severity() != null ? f.severity().getValue() : "suggestion",
                category, f.description(), true, prRef));
        }
    }
}
