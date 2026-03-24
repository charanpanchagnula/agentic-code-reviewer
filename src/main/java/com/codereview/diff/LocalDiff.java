package com.codereview.diff;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Obtains a {@link DiffPayload} from the local git repository by running {@code git diff}
 * subprocess commands.
 */
public class LocalDiff {

    /**
     * Returns staged changes ({@code git diff --cached}).
     *
     * @param repoRoot path to the git repository root
     * @return the parsed diff payload for all staged changes
     * @throws IOException          if the git subprocess fails
     * @throws InterruptedException if the calling thread is interrupted
     */
    public static DiffPayload staged(Path repoRoot) throws IOException, InterruptedException {
        return run(repoRoot, List.of("git", "diff", "--cached"), "local-staged");
    }

    /**
     * Returns a range diff (e.g. {@code HEAD~1} or {@code main..feature}).
     *
     * @param repoRoot path to the git repository root
     * @param ref      git ref expression passed to {@code git diff}
     * @return the parsed diff payload for the specified range
     * @throws IOException          if the git subprocess fails
     * @throws InterruptedException if the calling thread is interrupted
     */
    public static DiffPayload range(Path repoRoot, String ref) throws IOException, InterruptedException {
        return run(repoRoot, List.of("git", "diff", ref), "local-range");
    }

    /**
     * Returns staged changes restricted to the specified file paths.
     *
     * @param repoRoot path to the git repository root
     * @param files    the file paths to include (passed after {@code --} to git)
     * @return the parsed diff payload for the specified files
     * @throws IOException          if the git subprocess fails
     * @throws InterruptedException if the calling thread is interrupted
     */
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

    /**
     * Returns the URL of the {@code origin} remote, used to resolve bare PR numbers into
     * full URLs.
     *
     * @param repoRoot path to the git repository root
     * @return the remote URL string
     * @throws IOException          if the git subprocess fails or the remote is not set
     * @throws InterruptedException if the calling thread is interrupted
     */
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
