package com.claudereview.agent;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FinderAgentTest {
    @Test
    void buildsPromptWithDiff() {
        String tmpl = Templates.load(FocusArea.SECURITY);
        assertNotNull(tmpl);
        assertTrue(tmpl.length() > 10);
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
        var findings = FinderAgent.filterAndValidate(AnthropicClient.extractFindings(raw));
        assertEquals(1, findings.size());
        assertEquals("A.java", findings.get(0).file());
    }
}
