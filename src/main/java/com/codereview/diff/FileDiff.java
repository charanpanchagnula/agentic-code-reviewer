package com.codereview.diff;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Represents all changes to a single file within a diff, including parsed hunks and the
 * raw diff text.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record FileDiff(
    @JsonProperty("file_path") String filePath,
    @JsonProperty("old_file_path") String oldFilePath,
    @JsonProperty("change_type") ChangeType changeType,
    String language,
    List<Hunk> hunks,
    @JsonProperty("raw_diff") String rawDiff
) {
    /** Returns concatenated diff text suitable for sending to the LLM. */
    public String serialize() { return rawDiff != null ? rawDiff : ""; }
}
