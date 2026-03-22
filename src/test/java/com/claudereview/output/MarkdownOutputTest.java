package com.claudereview.output;
import com.claudereview.agent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class MarkdownOutputTest {
    @Test
    void writesMarkdownReport(@TempDir Path tmp) throws Exception {
        var finding = new Finding("1","Auth.java",10,12,Severity.HIGH,FocusArea.SECURITY,
            "SQL injection",null,0.9,null);
        var result = new PipelineResult(List.of(finding),
            new AggregatedUsage(List.of(), 100, 200, 0.001), 0, 1.5);
        Path out = tmp.resolve("REVIEW.md");
        MarkdownOutput.write(result, out.toString());
        String md = Files.readString(out);
        assertTrue(md.contains("## Code Review Report"));
        assertTrue(md.contains("Auth.java"));
        assertTrue(md.contains("SQL injection"));
    }
}
