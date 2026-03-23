package com.claudereview.memory;

import com.claudereview.agent.Finding;
import com.claudereview.agent.Severity;
import com.claudereview.agent.FocusArea;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class IngestAgentTest {
    MemoryDb db;

    @BeforeEach void setup(@TempDir Path tmp) throws Exception {
        db = MemoryDb.open(tmp.toString(), tmp.resolve("memory.db").toString());
    }
    @AfterEach void teardown() throws Exception { db.close(); }

    @Test
    void duplicateFindingSkipped() throws Exception {
        // Finding(id, file, line, endLine, severity, category, description, suggestedFix, confidence, codeSnippet)
        var finding = new Finding("id1", "Foo.java", 10, 10, Severity.CRITICAL,
            FocusArea.SECURITY, "SQL injection", null, 0.95, null);
        IngestAgent.ingest(db, List.of(finding), "pr/1");
        IngestAgent.ingest(db, List.of(finding), "pr/1"); // second run, same finding
        assertEquals(1, db.getFindingsForFiles(List.of("Foo.java")).size());
    }
}
