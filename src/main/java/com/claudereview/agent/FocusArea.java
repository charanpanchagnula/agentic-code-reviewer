package com.claudereview.agent;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum FocusArea {
    SECURITY("security"),
    LOGIC("logic"),
    PERFORMANCE("performance"),
    TYPES("types"),
    TESTS("tests");

    private final String value;

    FocusArea(String value) { this.value = value; }

    @JsonValue
    public String getValue() { return value; }

    @JsonCreator
    public static FocusArea fromString(String s) {
        for (FocusArea fa : values()) {
            if (fa.value.equalsIgnoreCase(s)) return fa;
        }
        throw new IllegalArgumentException("Unknown focus area: " + s);
    }

    public String templateName() { return "finder-" + value + ".md"; }
}
