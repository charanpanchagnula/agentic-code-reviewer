package com.codereview.output;
import com.codereview.agent.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.util.*;

/**
 * Writes a {@link com.codereview.agent.PipelineResult} as a GitHub Actions annotation JSON
 * array, suitable for use with the {@code actions/upload-artifact} or inline annotation APIs.
 */
public class AnnotationsOutput {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * Serialises {@code result} as a GitHub annotations JSON array and writes it to the
     * given path.
     *
     * @param result the pipeline result to serialise
     * @param path   output file path, or {@code "-"} to write to stdout
     * @throws IOException if the file cannot be written
     */
    public static void write(PipelineResult result, String path) throws IOException {
        List<Map<String, Object>> annotations = new ArrayList<>();
        for (Finding f : result.findings()) {
            if (f.file() == null) continue;
            annotations.add(Map.of(
                "path", f.file(),
                "start_line", f.line(),
                "end_line", f.endLine() > 0 ? f.endLine() : f.line(),
                "annotation_level", githubLevel(f.severity()),
                "message", f.description() + (f.suggestedFix() != null ? "\n\nFix: " + f.suggestedFix() : ""),
                "title", (f.category() != null ? OutputUtil.capitalize(f.category().getValue()) : "Finding") + " — " + (f.severity() != null ? f.severity().getValue() : "unknown")
            ));
        }
        try (Writer w = path.equals("-") ? new OutputStreamWriter(System.out) : new FileWriter(path)) {
            MAPPER.writeValue(w, annotations);
        }
    }

    private static String githubLevel(Severity s) {
        if (s == null) return "notice";
        return switch (s) {
            case CRITICAL, HIGH -> "failure";
            case MEDIUM -> "warning";
            default -> "notice";
        };
    }

}
