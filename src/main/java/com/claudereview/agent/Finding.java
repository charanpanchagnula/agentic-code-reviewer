package com.claudereview.agent;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Finding(
    String id,
    String file,
    int line,
    @JsonProperty("end_line") int endLine,
    Severity severity,
    FocusArea category,
    String description,
    @JsonProperty("suggested_fix") String suggestedFix,
    double confidence,
    @JsonProperty("code_snippet") String codeSnippet
) {
    public Finding() { this(null, null, 0, 0, null, null, null, null, 0.0, null); }
}
