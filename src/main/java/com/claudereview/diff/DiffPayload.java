package com.claudereview.diff;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DiffPayload(
    DiffSource source,
    List<FileDiff> files,
    @JsonProperty("pr_title") String prTitle,
    @JsonProperty("pr_description") String prDescription,
    @JsonProperty("base_ref") String baseRef,
    @JsonProperty("head_ref") String headRef,
    @JsonProperty("total_additions") int totalAdditions,
    @JsonProperty("total_deletions") int totalDeletions,
    @JsonProperty("pr_url") String prUrl
) {
    /** Returns full diff text for all files. */
    public String serializeDiff() {
        StringBuilder sb = new StringBuilder();
        for (FileDiff f : files) {
            sb.append(f.serialize()).append("\n");
        }
        return sb.toString();
    }

    /** Returns diff text for a subset of files. */
    public String serializeFileSubset(List<FileDiff> subset) {
        StringBuilder sb = new StringBuilder();
        for (FileDiff f : subset) {
            sb.append(f.serialize()).append("\n");
        }
        return sb.toString();
    }
}
