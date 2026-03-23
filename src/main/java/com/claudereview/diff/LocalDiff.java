package com.claudereview.diff;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class LocalDiff {

    /** Staged changes (git diff --cached) */
    public static DiffPayload staged(Path repoRoot) throws IOException, InterruptedException {
        return run(repoRoot, List.of("git", "diff", "--cached"), "local-staged");
    }

    /** Range diff e.g. HEAD~1 or main..feature */
    public static DiffPayload range(Path repoRoot, String ref) throws IOException, InterruptedException {
        return run(repoRoot, List.of("git", "diff", ref), "local-range");
    }

    /** Files filter — restrict to specific paths */
    public static DiffPayload stagedFiles(Path repoRoot, List<String> files)
            throws IOException, InterruptedException {
        List<String> cmd = new ArrayList<>(List.of("git", "diff", "--cached", "--"));
        cmd.addAll(files);
        return run(repoRoot, cmd, "local-staged");
    }

    private static DiffPayload run(Path repoRoot, List<String> cmd, String source)
            throws IOException, InterruptedException {
        Process p = new ProcessBuilder(cmd)
            .directory(repoRoot.toFile())
            .redirectErrorStream(true)
            .start();
        String out = new String(p.getInputStream().readAllBytes());
        int exitCode = p.waitFor();
        if (exitCode != 0) throw new IOException("git exited " + exitCode + ": " + out.strip());
        return DiffParser.parse(out, source);
    }

    /** Auto-detect origin remote URL for PR shorthand */
    public static String remoteUrl(Path repoRoot) throws IOException, InterruptedException {
        Process p = new ProcessBuilder("git", "remote", "get-url", "origin")
            .directory(repoRoot.toFile())
            .redirectErrorStream(true)
            .start();
        String url = new String(p.getInputStream().readAllBytes()).strip();
        int exitCode = p.waitFor();
        if (exitCode != 0) throw new IOException("git exited " + exitCode + ": " + url);
        return url;
    }
}
