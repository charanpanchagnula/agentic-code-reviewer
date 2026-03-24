package com.codereview.diff;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Classifies the kind of change a file underwent in a diff.
 */
public enum ChangeType {
    ADDED("added"), MODIFIED("modified"), DELETED("deleted"), RENAMED("renamed");

    private final String value;
    ChangeType(String value) { this.value = value; }

    /**
     * Returns the lowercase string value used in JSON serialisation.
     *
     * @return the JSON string representation of this change type
     */
    @JsonValue public String getValue() { return value; }
}
