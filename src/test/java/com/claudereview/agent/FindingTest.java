package com.claudereview.agent;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FindingTest {
    @Test
    void severityScoreOrdering() {
        assertTrue(Severity.CRITICAL.score() > Severity.HIGH.score());
        assertTrue(Severity.HIGH.score() > Severity.MEDIUM.score());
        assertTrue(Severity.MEDIUM.score() > Severity.SUGGESTION.score());
    }

    @Test
    void findingJsonRoundTrip() throws Exception {
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var f = new Finding("id1", "src/Auth.java", 42, 45,
            Severity.CRITICAL, FocusArea.SECURITY, "JWT expiry not checked",
            "Add expiry check", 0.95, "token.claims.exp");
        String json = mapper.writeValueAsString(f);
        assertTrue(json.contains("\"severity\":\"critical\""));
        assertTrue(json.contains("\"category\":\"security\""));
        var f2 = mapper.readValue(json, Finding.class);
        assertEquals(f.id(), f2.id());
        assertEquals(f.severity(), f2.severity());
    }
}
