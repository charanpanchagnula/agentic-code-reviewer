package com.claudereview.diff;

import java.util.List;

public record DiffPayload(
    DiffSource source,
    List<FileDiff> files,
    String prTitle,
    String prDescription,
    String baseRef,
    String headRef,
    int totalAdditions,
    int totalDeletions,
    String prUrl
) {
    /** Returns full diff text for all files. */
    public String serializeDiff() {
        StringBuilder sb = new StringBuilder();
        for (FileDiff f : files) {
            sb.append(f.rawDiff()).append("\n");
        }
        return sb.toString();
    }

    /** Returns diff text for a subset of files. */
    public String serializeFileSubset(List<FileDiff> subset) {
        StringBuilder sb = new StringBuilder();
        for (FileDiff f : subset) {
            sb.append(f.rawDiff()).append("\n");
        }
        return sb.toString();
    }
}
