package com.claudereview.diff;

import com.fasterxml.jackson.annotation.JsonValue;

public enum DiffSource {
    LOCAL_STAGED("local-staged"),
    LOCAL_RANGE("local-range"),
    GITHUB_PR("github-pr"),
    GITLAB_MR("gitlab-mr"),
    BITBUCKET_PR("bitbucket-pr");

    private final String value;
    DiffSource(String value) { this.value = value; }

    @JsonValue public String getValue() { return value; }
}
