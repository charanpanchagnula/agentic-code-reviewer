package com.codereview.diff;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * A single line within a diff {@link Hunk}, tagged with its {@link LineType} and
 * new/old line numbers.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DiffLine(
    LineType type,
    String content,
    @JsonProperty("line_number") int lineNumber,
    @JsonProperty("old_line_number") int oldLineNumber
) {}
