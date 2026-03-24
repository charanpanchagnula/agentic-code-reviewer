package com.codereview.diff;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Identifies where a {@link DiffPayload} originated (local git or a remote PR/MR).
 */
public enum DiffSource {
    LOCAL_STAGED("local-staged"),
    LOCAL_RANGE("local-range"),
    GITHUB_PR("github-pr"),
    GITLAB_MR("gitlab-mr"),
    BITBUCKET_PR("bitbucket-pr");

    private final String value;
    DiffSource(String value) { this.value = value; }

    /**
     * Returns the lowercase string value used in JSON serialisation.
     *
     * @return the JSON string representation of this source
     */
    @JsonValue public String getValue() { return value; }
}
