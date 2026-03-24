package com.codereview.agent;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Severity levels for code-review findings, ordered from most to least critical.
 */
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

    /**
     * Returns the lowercase string value used in JSON serialisation (e.g. {@code "critical"}).
     *
     * @return the JSON string representation of this severity
     */
    @JsonValue
    public String getValue() { return value; }

    /**
     * Returns the numeric priority score for sorting (higher = more severe).
     *
     * @return numeric score in the range 1–4
     */
    public int score() { return score; }

    /**
     * Deserialises a severity from a case-insensitive string (used by Jackson).
     *
     * @param s the string to parse
     * @return the matching {@code Severity}
     * @throws IllegalArgumentException if no match is found
     */
    @JsonCreator
    public static Severity fromString(String s) {
        for (Severity sv : values()) {
            if (sv.value.equalsIgnoreCase(s)) return sv;
        }
        throw new IllegalArgumentException("Unknown severity: " + s);
    }
}
