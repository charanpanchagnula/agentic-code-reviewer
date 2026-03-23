package com.claudereview.agent;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ParsersTest {
    @Test
    void parsesJsonResponse() throws Exception {
        String raw = """
            ```json
            [{"file":"Auth.java","line":10,"severity":"critical",
              "category":"security","description":"test","confidence":0.9}]
            ```
            """;
        var findings = Parsers.findings(raw);
        assertEquals(1, findings.size());
        assertEquals("Auth.java", findings.get(0).file());
        assertEquals(Severity.CRITICAL, findings.get(0).severity());
    }

    @Test
    void handlesEmptyArray() throws Exception {
        var findings = Parsers.findings("[]");
        assertTrue(findings.isEmpty());
    }

    @Test
    void handlesMalformedWithPreamble() throws Exception {
        String raw = "Here are the findings:\n[{\"file\":\"A.java\",\"line\":1," +
            "\"severity\":\"high\",\"category\":\"logic\",\"description\":\"x\",\"confidence\":0.8}]";
        var findings = Parsers.findings(raw);
        assertEquals(1, findings.size());
    }
}
