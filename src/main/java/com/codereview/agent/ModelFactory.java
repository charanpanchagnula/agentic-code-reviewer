package com.codereview.agent;

import com.codereview.config.Config;
import dev.langchain4j.model.anthropic.AnthropicChatModel;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;

/**
 * Factory that constructs a {@link ChatLanguageModel} from the active {@link Config}.
 *
 * <p>Supported providers: {@code anthropic} (default), {@code openai}, {@code google}.
 * API keys are read from environment variables ({@code ANTHROPIC_API_KEY},
 * {@code OPENAI_API_KEY}, {@code GOOGLE_API_KEY}).
 */
public class ModelFactory {

    /**
     * Creates a chat model for the provider and model name specified in {@code cfg}.
     *
     * @param cfg the review configuration
     * @return a ready-to-use {@link ChatLanguageModel}
     * @throws IllegalStateException if the required API key environment variable is not set
     */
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
