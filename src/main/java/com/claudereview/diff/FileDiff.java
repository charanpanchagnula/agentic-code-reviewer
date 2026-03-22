package com.claudereview.diff;

import java.util.List;

public record FileDiff(
    String filePath,
    String oldFilePath,
    ChangeType changeType,
    String language,
    List<Hunk> hunks,
    String rawDiff
) {
    /** Returns concatenated diff text suitable for sending to the LLM. */
    public String serialize() { return rawDiff != null ? rawDiff : ""; }
}
