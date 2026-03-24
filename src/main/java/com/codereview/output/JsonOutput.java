package com.codereview.output;
import com.codereview.agent.PipelineResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.time.Instant;
import java.util.*;

/**
 * Writes a {@link com.codereview.agent.PipelineResult} as a JSON report.
 */
public class JsonOutput {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * Serialises {@code result} to JSON and writes it to the given path.
     *
     * @param result the pipeline result to serialise
     * @param path   output file path, or {@code "-"} to write to stdout
     * @throws IOException if the file cannot be written
     */
    public static void write(PipelineResult result, String path) throws IOException {
        var report = Map.of(
            "generated_at", Instant.now().toString(),
            "findings", result.findings(),
            "summary", Map.of(
                "total", result.findings().size(),
                "skipped", result.skippedCount(),
                "duration_secs", result.durationSecs()
            )
        );
        try (Writer w = path.equals("-") ? new OutputStreamWriter(System.out) : new FileWriter(path)) {
            MAPPER.writeValue(w, report);
        }
    }
}
