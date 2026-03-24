package com.codereview.diff;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * A contiguous block of changes from a unified diff, bounded by a {@code @@} hunk header.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Hunk(
    @JsonProperty("old_start") int oldStart,
    @JsonProperty("old_lines") int oldLines,
    @JsonProperty("new_start") int newStart,
    @JsonProperty("new_lines") int newLines,
    List<DiffLine> lines
) {}
