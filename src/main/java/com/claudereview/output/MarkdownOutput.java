package com.claudereview.output;
import com.claudereview.agent.*;
import java.io.*;
import java.time.Instant;
import java.util.*;

public class MarkdownOutput {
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
            sb.append("### ").append(capitalize(entry.getKey().getValue())).append(" (").append(entry.getValue().size()).append(")\n\n");
            for (Finding f : entry.getValue()) {
                sb.append("#### ").append(f.file()).append(":").append(f.line()).append("\n");
                sb.append("> **").append(f.category() != null ? capitalize(f.category().getValue()) : "").append("** — ");
                sb.append(f.description()).append("\n\n");
                if (f.suggestedFix() != null && !f.suggestedFix().isBlank()) {
                    sb.append("**Fix:** ").append(f.suggestedFix()).append("\n\n");
                }
                sb.append("_Confidence: ").append("%.0f%%".formatted(f.confidence() * 100)).append("_\n\n");
            }
        }

        sb.append("---\n");
        sb.append("**Total:** ").append(result.findings().size()).append(" findings");
        sb.append(" | **Cost:** $").append("%.4f".formatted(result.usage().estimatedCostUsd()));
        sb.append(" | **Time:** ").append("%.1fs".formatted(result.durationSecs())).append("\n");

        try (Writer w = path.equals("-") ? new OutputStreamWriter(System.out) : new FileWriter(path)) {
            w.write(sb.toString());
        }
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
