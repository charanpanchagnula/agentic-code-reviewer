package com.claudereview.output;

import com.claudereview.agent.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AnnotationsOutputTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void writesAnnotationWithAllFields(@TempDir Path tmp) throws Exception {
        var finding = new Finding("1","src/Auth.java",42,45,Severity.CRITICAL,
            FocusArea.SECURITY,"SQL injection","Use prepared statements",0.95,null);
        var result = new PipelineResult(List.of(finding), 0, 1.0);
        Path out = tmp.resolve("annotations.json");
        AnnotationsOutput.write(result, out.toString());
        JsonNode root = MAPPER.readTree(Files.readString(out));
        assertTrue(root.isArray());
        assertEquals(1, root.size());
        JsonNode ann = root.get(0);
        assertEquals("src/Auth.java", ann.get("path").asText());
        assertEquals(42, ann.get("start_line").asInt());
        assertEquals("failure", ann.get("annotation_level").asText());
        assertTrue(ann.get("message").asText().contains("SQL injection"));
        assertTrue(ann.get("title").asText().contains("critical"));
    }

    @Test
    void handlesNullSeverityWithoutNpe(@TempDir Path tmp) throws Exception {
        // This is the critical bug fix regression test
        var finding = new Finding("1","A.java",1,1,null,
            FocusArea.LOGIC,"some issue",null,0.8,null);
        var result = new PipelineResult(List.of(finding), 0, 1.0);
        Path out = tmp.resolve("annotations.json");
        // Must not throw NPE
        assertDoesNotThrow(() -> AnnotationsOutput.write(result, out.toString()));
        JsonNode root = MAPPER.readTree(Files.readString(out));
        assertEquals("notice", root.get(0).get("annotation_level").asText());
        assertTrue(root.get(0).get("title").asText().contains("unknown"));
    }

    @Test
    void skipsAnnotationsWithNullFile(@TempDir Path tmp) throws Exception {
        var finding = new Finding("1",null,1,1,Severity.HIGH,FocusArea.LOGIC,"desc",null,0.9,null);
        var result = new PipelineResult(List.of(finding), 0, 1.0);
        Path out = tmp.resolve("annotations.json");
        AnnotationsOutput.write(result, out.toString());
        JsonNode root = MAPPER.readTree(Files.readString(out));
        assertEquals(0, root.size()); // finding with null file is skipped
    }
}
