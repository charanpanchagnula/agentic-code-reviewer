package com.claudereview.output;
import com.claudereview.agent.PipelineResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.time.Instant;
import java.util.*;

public class JsonOutput {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static void write(PipelineResult result, String path) throws IOException {
        var report = Map.of(
            "generated_at", Instant.now().toString(),
            "findings", result.findings(),
            "summary", Map.of(
                "total", result.findings().size(),
                "skipped", result.skippedCount(),
                "duration_secs", result.durationSecs(),
                "estimated_cost_usd", result.usage().estimatedCostUsd()
            ),
            "usage", result.usage()
        );
        try (Writer w = path.equals("-") ? new OutputStreamWriter(System.out) : new FileWriter(path)) {
            MAPPER.writeValue(w, report);
        }
    }
}
