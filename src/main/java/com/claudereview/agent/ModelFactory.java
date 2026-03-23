package com.claudereview.agent;

import com.claudereview.config.Config;
import dev.langchain4j.model.anthropic.AnthropicChatModel;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;

public class ModelFactory {

    public static ChatLanguageModel create(Config cfg) {
        return switch (cfg.provider()) {
            case "openai" -> OpenAiChatModel.builder()
                    .apiKey(env("OPENAI_API_KEY"))
                    .modelName(cfg.model())
                    .maxTokens(cfg.maxTokensPerAgent())
                    .temperature(0.2)
                    .build();
            case "google" -> GoogleAiGeminiChatModel.builder()
                    .apiKey(env("GOOGLE_API_KEY"))
                    .modelName(cfg.model())
                    .maxOutputTokens(cfg.maxTokensPerAgent())
                    .temperature(0.2)
                    .build();
            default -> AnthropicChatModel.builder()
                    .apiKey(env("ANTHROPIC_API_KEY"))
                    .modelName(cfg.model())
                    .maxTokens(cfg.maxTokensPerAgent())
                    .temperature(0.2)
                    .build();
        };
    }

    private static String env(String key) {
        String val = System.getenv(key);
        if (val == null) throw new IllegalStateException(key + " is not set");
        return val;
    }
}
