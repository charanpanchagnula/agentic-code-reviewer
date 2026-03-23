package com.claudereview.memory;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class QueryAgentTest {
    MemoryDb db;

    @BeforeEach void setup(@TempDir Path tmp) throws Exception {
        db = MemoryDb.open(tmp.toString(), tmp.resolve("memory.db").toString());
    }
    @AfterEach void teardown() throws Exception { db.close(); }

    @Test
    void queryIncludesInstructions() throws Exception {
        db.insertFinding(new MemoryDb.FindingRecord(
            "id1", "Foo.java", 10, "critical", "security", "SQL injection", true, "pr/1"));
        String ctx = QueryAgent.query(db, List.of("Foo.java"));
        assertTrue(ctx.contains("DO NOT re-report"), "Should include LLM instruction");
        assertTrue(ctx.contains("SQL injection"), "Should include the finding");
    }

    @Test
    void emptyDbReturnsEmpty() throws Exception {
        assertEquals("", QueryAgent.query(db, List.of("Missing.java")));
    }
}
