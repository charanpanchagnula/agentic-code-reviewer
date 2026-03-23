package com.claudereview.agent;

import com.claudereview.config.Config;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import java.util.*;
import java.util.Set;

public class FinderAgent {
    private static final String SYSTEM = """
        You are a code review expert. Respond with ONLY a valid JSON array.
        No markdown fences, no explanation. Just raw JSON. If no issues: []""";

    public static List<Finding> run(FocusArea focus, String diffText,
                                     String memoryContext, Set<String> knownKeys,
                                     Config cfg, ChatLanguageModel model) throws Exception {
        String prompt = Templates.load(focus)
                .replace("{{DIFF}}", truncate(diffText, cfg.maxTokensPerAgent() * 4 * 60 / 100));
        if (memoryContext != null && !memoryContext.isBlank())
            prompt = memoryContext + "\n\n" + prompt;

        String raw = model.generate(SystemMessage.from(SYSTEM), UserMessage.from(prompt))
                .content().text();
        List<Finding> validated = filterAndValidate(Parsers.findings(raw));
        return filterKnown(validated, knownKeys);
    }

    public static List<Finding> filterKnown(List<Finding> findings, Set<String> knownKeys) {
        if (knownKeys == null || knownKeys.isEmpty()) return findings;
        return findings.stream()
            .filter(f -> {
                String cat = f.category() != null ? f.category().getValue() : "logic";
                return !knownKeys.contains(f.file() + ":" + f.line() + ":" + cat);
            })
            .toList();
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
