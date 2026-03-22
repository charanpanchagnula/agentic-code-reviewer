package com.claudereview.output;
import com.claudereview.agent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class JsonOutputTest {
    @Test
    void writesValidJson(@TempDir Path tmp) throws Exception {
        var finding = new Finding("1","A.java",10,12,Severity.HIGH,FocusArea.SECURITY,
            "SQL injection",null,0.9,null);
        var usage = new AggregatedUsage(List.of(), 100, 200, 0.001);
        var result = new PipelineResult(List.of(finding), usage, 0, 1.5);
        Path out = tmp.resolve("report.json");
        JsonOutput.write(result, out.toString());
        String json = Files.readString(out);
        assertTrue(json.contains("\"severity\":\"high\""));
        assertTrue(json.contains("SQL injection"));
    }
}
