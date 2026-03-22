package com.claudereview.diff;

import com.fasterxml.jackson.annotation.JsonValue;

public enum LineType {
    ADDED("added"), REMOVED("removed"), CONTEXT("context");

    private final String value;
    LineType(String value) { this.value = value; }

    @JsonValue public String getValue() { return value; }
}
