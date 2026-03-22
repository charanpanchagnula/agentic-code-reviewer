package com.claudereview.memory;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class MemoryDbTest {
    MemoryDb db;

    @BeforeEach void setup(@TempDir Path tmp) throws Exception {
        db = MemoryDb.open(tmp.toString(), tmp.resolve("memory.db").toString());
    }
    @AfterEach void teardown() throws Exception { db.close(); }

    @Test
    void insertAndQueryFinding() throws Exception {
        var record = new MemoryDb.FindingRecord("id1","src/Auth.java",42,"critical","security","JWT bug",true,"pr/123");
        db.insertFinding(record);
        List<MemoryDb.FindingRecord> results = db.getFindingsForFiles(List.of("src/Auth.java"));
        assertEquals(1, results.size());
        assertEquals("JWT bug", results.get(0).description());
    }

    @Test
    void falsePositiveThreshold() throws Exception {
        assertFalse(db.isFalsePositive("f.java","security","hash1"));
        db.recordFalsePositive("f.java","security","hash1");
        assertFalse(db.isFalsePositive("f.java","security","hash1"));
        db.recordFalsePositive("f.java","security","hash1");
        assertTrue(db.isFalsePositive("f.java","security","hash1"));
    }
}
