package com.codereview.memory;

import com.codereview.agent.Finding;
import java.util.List;
import java.util.UUID;

/**
 * Persists accepted findings into the memory database after a review run.
 */
public class IngestAgent {
    /**
     * Inserts each finding into {@code db}, skipping exact duplicates already stored for
     * the same file, line, and category.
     *
     * @param db       the memory database to write to
     * @param findings the accepted findings to persist
     * @param prRef    a label for the originating review (PR URL or {@code "local"})
     * @throws Exception on database write errors
     */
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
