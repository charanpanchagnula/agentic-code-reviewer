package com.claudereview.agent;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum Severity {
    CRITICAL("critical", 4),
    HIGH("high", 3),
    MEDIUM("medium", 2),
    SUGGESTION("suggestion", 1);

    private final String value;
    private final int score;

    Severity(String value, int score) {
        this.value = value;
        this.score = score;
    }

    @JsonValue
    public String getValue() { return value; }

    public int score() { return score; }

    @JsonCreator
    public static Severity fromString(String s) {
        for (Severity sv : values()) {
            if (sv.value.equalsIgnoreCase(s)) return sv;
        }
        throw new IllegalArgumentException("Unknown severity: " + s);
    }
}
