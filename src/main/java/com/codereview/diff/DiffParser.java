package com.codereview.diff;

import java.util.*;
import java.util.regex.*;

/**
 * Parses a unified diff string into a structured {@link DiffPayload} containing
 * per-file hunks and line-level change information.
 */
public class DiffParser {
    private static final Pattern HUNK_HEADER = Pattern.compile(
        "^@@ -(\\d+),?(\\d*) \\+(\\d+),?(\\d*) @@");
    private static final Pattern DIFF_GIT = Pattern.compile(
        "^diff --git a/(.+) b/(.+)$");
    private static final Map<String, String> LANG_BY_EXT = Map.ofEntries(
        Map.entry(".java", "java"), Map.entry(".go", "go"),
        Map.entry(".py", "python"), Map.entry(".ts", "typescript"),
        Map.entry(".tsx", "typescript"), Map.entry(".js", "javascript"),
        Map.entry(".kt", "kotlin"), Map.entry(".rs", "rust"),
        Map.entry(".cs", "csharp"), Map.entry(".rb", "ruby"),
        Map.entry(".yml", "yaml"), Map.entry(".yaml", "yaml"),
        Map.entry(".json", "json"), Map.entry(".sql", "sql"),
        Map.entry(".sh", "bash"), Map.entry(".tf", "hcl")
    );

    /**
     * Parses a unified diff string into a {@link DiffPayload}.
     *
     * <p>Binary files and other unsupported sections are silently skipped with a warning to
     * {@code stderr}.
     *
     * @param raw       the raw unified diff text
     * @param sourceStr the source identifier (e.g. {@code "local-staged"}, {@code "github-pr"})
     * @return the parsed payload with per-file diffs and aggregate addition/deletion counts
     * @throws IllegalArgumentException if {@code raw} is null or blank
     */
    public static DiffPayload parse(String raw, String sourceStr) {
        if (raw == null || raw.isBlank())
            throw new IllegalArgumentException("no changes to review");

        DiffSource source = DiffSource.LOCAL_STAGED;
        for (DiffSource ds : DiffSource.values()) {
            if (ds.getValue().equals(sourceStr)) { source = ds; break; }
        }

        List<FileDiff> files = new ArrayList<>();
        for (String section : splitOnDiffGit(raw)) {
            if (section.isBlank()) continue;
            try {
                files.add(parseFileDiff(section));
            } catch (IllegalArgumentException e) {
                // Skip binary files and other intentionally unsupported sections
                if (!e.getMessage().contains("binary file")) {
                    System.err.println("[agentic-code-reviewer] Warning: skipping diff section: " + e.getMessage());
                }
            }
        }

        int adds = 0, dels = 0;
        for (FileDiff f : files) {
            for (Hunk h : f.hunks()) {
                for (DiffLine l : h.lines()) {
                    if (l.type() == LineType.ADDED) adds++;
                    else if (l.type() == LineType.REMOVED) dels++;
                }
            }
        }
        return new DiffPayload(source, files, null, null, null, null, adds, dels, null);
    }

    private static List<String> splitOnDiffGit(String raw) {
        List<String> sections = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String line : raw.split("\n", -1)) {
            if (line.startsWith("diff --git ") && !current.isEmpty()) {
                sections.add(current.toString());
                current = new StringBuilder();
            }
            current.append(line).append("\n");
        }
        if (!current.isEmpty()) sections.add(current.toString());
        return sections;
    }

    private static FileDiff parseFileDiff(String section) {
        String[] lines = section.split("\n", -1);
        String filePath = "", oldFilePath = "";
        ChangeType changeType = ChangeType.MODIFIED;

        Matcher m = DIFF_GIT.matcher(lines[0]);
        if (m.matches()) {
            oldFilePath = m.group(1);
            filePath = m.group(2);
            if (oldFilePath.equals(filePath)) oldFilePath = "";
        }

        String lang = "";
        int dot = filePath.lastIndexOf('.');
        if (dot >= 0) lang = LANG_BY_EXT.getOrDefault(filePath.substring(dot), "");

        for (String line : lines) {
            if (line.startsWith("--- /dev/null")) changeType = ChangeType.ADDED;
            else if (line.startsWith("+++ /dev/null")) changeType = ChangeType.DELETED;
            else if (line.startsWith("rename from")) changeType = ChangeType.RENAMED;
            else if (line.startsWith("Binary files"))
                throw new IllegalArgumentException("binary file");
        }

        List<Hunk> hunks = parseHunks(lines);
        return new FileDiff(filePath, oldFilePath, changeType, lang, hunks, section);
    }

    private static List<Hunk> parseHunks(String[] lines) {
        List<Hunk> hunks = new ArrayList<>();
        List<DiffLine> current = null;
        int[] hunkMeta = null;
        int newLine = 0, oldLine = 0;

        for (String line : lines) {
            Matcher m = HUNK_HEADER.matcher(line);
            if (m.find()) {
                if (current != null && hunkMeta != null)
                    hunks.add(new Hunk(hunkMeta[0], hunkMeta[1], hunkMeta[2], hunkMeta[3], current));
                int os = Integer.parseInt(m.group(1));
                int ol = m.group(2).isEmpty() ? 1 : Integer.parseInt(m.group(2));
                int ns = Integer.parseInt(m.group(3));
                int nl = m.group(4).isEmpty() ? 1 : Integer.parseInt(m.group(4));
                hunkMeta = new int[]{os, ol, ns, nl};
                current = new ArrayList<>();
                newLine = ns; oldLine = os;
                continue;
            }
            if (current == null) continue;
            if (line.startsWith("+") && !line.startsWith("+++")) {
                current.add(new DiffLine(LineType.ADDED, line.substring(1), newLine++, 0));
            } else if (line.startsWith("-") && !line.startsWith("---")) {
                current.add(new DiffLine(LineType.REMOVED, line.substring(1), 0, oldLine++));
            } else {
                String content = line.isEmpty() ? "" : line.substring(1);
                current.add(new DiffLine(LineType.CONTEXT, content, newLine++, oldLine++));
            }
        }
        if (current != null && hunkMeta != null)
            hunks.add(new Hunk(hunkMeta[0], hunkMeta[1], hunkMeta[2], hunkMeta[3], current));
        return hunks;
    }
}
