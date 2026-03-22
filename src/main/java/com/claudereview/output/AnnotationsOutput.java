package com.claudereview.output;
import com.claudereview.agent.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.util.*;

public class AnnotationsOutput {
    private static final ObjectMapper MAPPER = new ObjectMapper();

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
                "title", (f.category() != null ? capitalize(f.category().getValue()) : "Finding") + " — " + f.severity().getValue()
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

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
