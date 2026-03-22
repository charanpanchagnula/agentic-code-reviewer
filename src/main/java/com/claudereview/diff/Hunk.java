package com.claudereview.diff;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Hunk(
    @JsonProperty("old_start") int oldStart,
    @JsonProperty("old_lines") int oldLines,
    @JsonProperty("new_start") int newStart,
    @JsonProperty("new_lines") int newLines,
    List<DiffLine> lines
) {}
