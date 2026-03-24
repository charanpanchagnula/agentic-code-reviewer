package com.codereview.agent;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * The review focus areas assigned to individual {@link FinderAgent} instances.
 * Each value maps to a dedicated prompt template on disk.
 */
public enum FocusArea {
    SECURITY("security"),
    LOGIC("logic"),
    PERFORMANCE("performance"),
    TYPES("types"),
    TESTS("tests");

    private final String value;

    FocusArea(String value) { this.value = value; }

    /**
     * Returns the lowercase string value used in JSON serialisation (e.g. {@code "security"}).
     *
     * @return the JSON string representation of this focus area
     */
    @JsonValue
    public String getValue() { return value; }

    /**
     * Deserialises a focus area from a case-insensitive string (used by Jackson).
     *
     * @param s the string to parse
     * @return the matching {@code FocusArea}
     * @throws IllegalArgumentException if no match is found
     */
    @JsonCreator
    public static FocusArea fromString(String s) {
        for (FocusArea fa : values()) {
            if (fa.value.equalsIgnoreCase(s)) return fa;
        }
        throw new IllegalArgumentException("Unknown focus area: " + s);
    }

    /**
     * Returns the classpath resource name of the prompt template for this focus area.
     *
     * @return template filename, e.g. {@code "finder-security.md"}
     */
    public String templateName() { return "finder-" + value + ".md"; }
}
