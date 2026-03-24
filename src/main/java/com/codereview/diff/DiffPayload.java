package com.codereview.diff;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Top-level container for a parsed diff, including the list of changed files and optional
 * PR/MR metadata.
 */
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
}
