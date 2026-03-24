package com.codereview.output;
import com.codereview.agent.*;
import java.io.*;
import java.time.Instant;
import java.util.*;

/**
 * Writes a {@link com.codereview.agent.PipelineResult} as a human-readable Markdown report,
 * grouped by severity.
 */
public class MarkdownOutput {
    /**
     * Renders {@code result} as Markdown and writes it to the given path.
     *
     * @param result the pipeline result to render
     * @param path   output file path, or {@code "-"} to write to stdout
     * @throws IOException if the file cannot be written
     */
    public static void write(PipelineResult result, String path) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("## Code Review Report\n\n");
        sb.append("_Generated: ").append(Instant.now()).append("_\n\n");

        Map<Severity, List<Finding>> bySev = new LinkedHashMap<>();
        for (Severity s : new Severity[]{Severity.CRITICAL, Severity.HIGH, Severity.MEDIUM, Severity.SUGGESTION}) {
            bySev.put(s, new ArrayList<>());
        }
        for (Finding f : result.findings()) {
            if (f.severity() != null) bySev.computeIfAbsent(f.severity(), k -> new ArrayList<>()).add(f);
        }

        for (Map.Entry<Severity, List<Finding>> entry : bySev.entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            sb.append("### ").append(OutputUtil.capitalize(entry.getKey().getValue())).append(" (").append(entry.getValue().size()).append(")\n\n");
            for (Finding f : entry.getValue()) {
                sb.append("#### ").append(f.file()).append(":").append(f.line()).append("\n");
                sb.append("> **").append(f.category() != null ? OutputUtil.capitalize(f.category().getValue()) : "").append("** — ");
                sb.append(f.description()).append("\n\n");
                if (f.suggestedFix() != null && !f.suggestedFix().isBlank()) {
                    sb.append("**Fix:** ").append(f.suggestedFix()).append("\n\n");
                }
                sb.append("_Confidence: ").append("%.0f%%".formatted(f.confidence() * 100)).append("_\n\n");
            }
        }

        sb.append("---\n");
        sb.append("**Total:** ").append(result.findings().size()).append(" findings");
        sb.append(" | **Time:** ").append("%.1fs".formatted(result.durationSecs())).append("\n");

        try (Writer w = path.equals("-") ? new OutputStreamWriter(System.out) : new FileWriter(path)) {
            w.write(sb.toString());
        }
    }

}
