package com.claudereview.agent;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AggregatedUsage(
    @JsonProperty("by_agent") List<TokenUsage> byAgent,
    @JsonProperty("total_input_tokens") int totalInputTokens,
    @JsonProperty("total_output_tokens") int totalOutputTokens,
    @JsonProperty("estimated_cost_usd") double estimatedCostUsd
) {
    public AggregatedUsage() { this(List.of(), 0, 0, 0.0); }
}
