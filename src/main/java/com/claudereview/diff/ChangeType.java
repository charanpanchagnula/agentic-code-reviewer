package com.claudereview.diff;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ChangeType {
    ADDED("added"), MODIFIED("modified"), DELETED("deleted"), RENAMED("renamed");

    private final String value;
    ChangeType(String value) { this.value = value; }

    @JsonValue public String getValue() { return value; }
}
