package com.claudereview.memory;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class ConsolidationAgentTest {

    @Test
    void belowThresholdDoesNothing(@TempDir Path tmp) throws Exception {
        try (MemoryDb db = MemoryDb.open(tmp.toString(), tmp.resolve("m.db").toString())) {
            // insert 4 findings — below threshold of 5
            for (int i = 0; i < 4; i++) {
                db.insertFinding(new MemoryDb.FindingRecord(
                    "id" + i, "Foo.java", i, "high", "security", "desc" + i, true, "pr/1"));
            }
            // consolidate with a null model — if it tries to call the model it will NPE
            ConsolidationAgent.consolidate(db, null, null);
            assertEquals(0, db.getRecentConsolidations(10).size());
        }
    }
}
