package com.claudereview.agent;
import com.claudereview.config.Config;
import java.util.*;

public class FinderAgent {
    private static final String SYSTEM = """
        You are a code review expert. Respond with ONLY a valid JSON array.
        No markdown fences, no explanation. Just raw JSON. If no issues: []""";

    public static List<Finding> run(FocusArea focus, String diffText,
                                     String memoryContext, Config cfg) throws Exception {
        String template = Templates.load(focus);
        diffText = truncate(diffText, cfg.maxTokensPerAgent() * 4 * 60 / 100);
        String prompt = template.replace("{{DIFF}}", diffText);
        if (memoryContext != null && !memoryContext.isBlank())
            prompt = memoryContext + "\n\n" + prompt;
        var resp = AnthropicClient.call(cfg.model(), cfg.maxTokensPerAgent(), SYSTEM, prompt);
        return filterAndValidate(AnthropicClient.extractFindings(resp.text()));
    }

    public static List<Finding> filterAndValidate(List<Finding> raw) {
        List<Finding> out = new ArrayList<>();
        for (Finding f : raw) {
            if (f.file() == null || f.description() == null) continue;
            if (f.confidence() < 0.4) continue;
            out.add(f);
        }
        return out;
    }

    private static String truncate(String text, int maxChars) {
        if (text.length() <= maxChars) return text;
        StringBuilder sb = new StringBuilder();
        for (String line : text.split("\n", -1)) {
            if (sb.length() + line.length() > maxChars) {
                sb.append("\n// [DIFF TRUNCATED]"); break;
            }
            sb.append(line).append("\n");
        }
        return sb.toString();
    }
}
