package com.claudereview.agent;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Set;

class FinderAgentTest {
    @Test
    void buildsPromptWithDiff() {
        String tmpl = Templates.load(FocusArea.SECURITY);
        assertNotNull(tmpl);
        assertTrue(tmpl.length() > 10);
    }

    @Test
    void knownFindingIsFiltered() {
        var known = Set.of("Foo.java:10:security");
        // Finding(id, file, line, endLine, severity, category, description, suggestedFix, confidence, codeSnippet)
        var findings = List.of(
            new Finding("id1", "Foo.java", 10, 10, Severity.CRITICAL, FocusArea.SECURITY, "SQL injection", null, 0.95, null),
            new Finding("id2", "Foo.java", 20, 20, Severity.HIGH, FocusArea.SECURITY, "Hardcoded secret", null, 0.90, null)
        );
        var result = FinderAgent.filterKnown(findings, known);
        assertEquals(1, result.size());
        assertEquals(20, result.get(0).line());
    }

    @Test
    void filtersLowConfidenceFindings() throws Exception {
        String raw = """
            [
              {"file":"A.java","line":1,"severity":"high","category":"security",
               "description":"SQL injection","confidence":0.9},
              {"file":"B.java","line":2,"severity":"medium","category":"logic",
               "description":"NPE risk","confidence":0.3}
            ]
            """;
        var findings = FinderAgent.filterAndValidate(Parsers.findings(raw));
        assertEquals(1, findings.size());
        assertEquals("A.java", findings.get(0).file());
    }
}
