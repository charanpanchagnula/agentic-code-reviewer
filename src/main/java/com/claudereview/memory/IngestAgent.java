package com.claudereview.memory;

import com.claudereview.agent.Finding;
import java.util.List;
import java.util.UUID;

public class IngestAgent {
    public static void ingest(MemoryDb db, List<Finding> findings, String prRef) throws Exception {
        for (Finding f : findings) {
            db.insertFinding(new MemoryDb.FindingRecord(
                f.id() != null ? f.id() : UUID.randomUUID().toString(),
                f.file(), f.line(),
                f.severity() != null ? f.severity().getValue() : "suggestion",
                f.category() != null ? f.category().getValue() : "logic",
                f.description(), true, prRef));
        }
    }
}
