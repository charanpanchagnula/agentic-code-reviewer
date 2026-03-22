package com.claudereview.diff;

public record DiffLine(
    LineType type,
    String content,
    int lineNumber,
    int oldLineNumber
) {}
