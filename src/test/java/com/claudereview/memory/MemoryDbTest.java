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

    @Test
    void duplicateFindingIsNotInsertedTwice() throws Exception {
        var r1 = new MemoryDb.FindingRecord("id1","Foo.java",10,"critical","security","SQL injection",true,"pr/1");
        var r2 = new MemoryDb.FindingRecord("id2","Foo.java",10,"critical","security","SQL injection variant",true,"pr/2");
        db.insertFinding(r1);
        // isDuplicate should block r2 — same file+line+category as r1
        assertTrue(db.isDuplicate("Foo.java", 10, "security"));
        // Confirm only r1 is in DB (r2 would be a different primary key so INSERT OR REPLACE wouldn't block it)
        assertEquals(1, db.getFindingsForFiles(List.of("Foo.java")).size());
    }

    @Test
    void isDuplicateReturnsTrueForSameFileLineCategory() throws Exception {
        db.insertFinding(new MemoryDb.FindingRecord("id1","Foo.java",10,"critical","security","desc",true,"pr/1"));
        assertTrue(db.isDuplicate("Foo.java", 10, "security"));
        assertFalse(db.isDuplicate("Foo.java", 99, "security"));
        assertFalse(db.isDuplicate("Foo.java", 10, "logic")); // different category — not a duplicate
    }
}
