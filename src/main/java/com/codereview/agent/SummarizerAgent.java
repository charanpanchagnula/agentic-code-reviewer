package com.codereview.agent;

import com.codereview.diff.DiffPayload;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;

/**
 * AI agent that produces a plain-English summary of a pull request's intent.
 *
 * <p>The summary is injected into every finder agent's prompt so that the finders can
 * anchor their analysis to what the PR is actually trying to do, reducing false positives
 * caused by reviewing diff lines without understanding the surrounding context.
 */
public class SummarizerAgent {
    private static final String SYSTEM = "You are a senior software engineer. Be concise and factual.";
    private static final int MAX_DIFF_CHARS = 4_000;

    /**
     * Summarizes the given diff payload in 3–5 plain-English sentences.
     *
     * <p>Returns an empty string on any LLM error so callers can degrade gracefully.
     *
     * @param payload the parsed diff, including optional PR title and description
     * @param model   the LLM to call
     * @return a plain-text summary, or {@code ""} if the call fails or the diff is empty
     */
    public static String summarize(DiffPayload payload, ChatLanguageModel model) {
        String diff = payload.files().stream()
            .map(f -> f.rawDiff() != null ? f.rawDiff() : "")
            .reduce("", String::concat);
        if (diff.isBlank()) return "";
        if (diff.length() > MAX_DIFF_CHARS) diff = diff.substring(0, MAX_DIFF_CHARS) + "\n// [DIFF TRUNCATED]";

        String title = payload.prTitle() != null ? payload.prTitle() : "";
        String desc  = payload.prDescription() != null ? payload.prDescription() : "";

        String prompt = """
            Summarize what this pull request does in 3-5 sentences.
            Cover: what problem it solves, what approach it takes, and which components are affected.
            Do not repeat the title verbatim. Do not use bullet points or markdown.

            PR Title: %s
            PR Description: %s

            Diff:
            %s

            Respond with plain text only. 3-5 sentences maximum.
            """.formatted(title, desc, diff);

        try {
            return model.generate(SystemMessage.from(SYSTEM), UserMessage.from(prompt)).content().text().strip();
        } catch (Exception e) {
            return "";
        }
    }
}
