package com.codereview.diff;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Classifies a single line in a diff as added, removed, or unchanged context.
 */
public enum LineType {
    ADDED("added"), REMOVED("removed"), CONTEXT("context");

    private final String value;
    LineType(String value) { this.value = value; }

    /**
     * Returns the lowercase string value used in JSON serialisation.
     *
     * @return the JSON string representation of this line type
     */
    @JsonValue public String getValue() { return value; }
}
