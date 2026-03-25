package com.codereview.agent;

import com.codereview.config.Config;
import com.codereview.diff.DiffPayload;
import com.codereview.diff.FileDiff;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.*;

/**
 * Gathers branch-level context for the changed files before the finder agents run.
 *
 * <p>Context includes:
 * <ul>
 *   <li>File snapshots from the base branch (first {@value #MAX_FILE_LINES} lines each)</li>
 *   <li>Recent commit history per file ({@code git log --oneline -10})</li>
 *   <li>Existing review comments on the PR (GitHub, GitLab, Bitbucket)</li>
 * </ul>
 *
 * <p>All failures are silently swallowed so that context gathering never blocks a review.
 */
public class BranchContextAgent {
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MAX_FILE_LINES = 120;
    private static final int MAX_FILES      = 8;
    private static final int MAX_CHARS      = 8_000;

    private static final Pattern GH_URL = Pattern.compile("github\\.com/([^/]+)/([^/]+)/pull/(\\d+)");
    private static final Pattern GL_URL = Pattern.compile("/([^/]+)/([^/]+)/-/merge_requests/(\\d+)");
    private static final Pattern BB_URL = Pattern.compile("bitbucket\\.org/([^/]+)/([^/]+)/pull-requests/(\\d+)");

    /**
     * Assembles a context block covering base-branch file state, commit history, and past
     * PR review comments for the files touched in {@code payload}.
     *
     * @param repoRoot the local repository root (used for git subprocess calls)
     * @param payload  the parsed diff payload
     * @param cfg      review configuration (tokens, base branch name)
     * @return a formatted context string ready for injection into finder prompts,
     *         or an empty string if nothing useful was gathered
     */
    public static String gather(Path repoRoot, DiffPayload payload, Config cfg) {
        var sb = new StringBuilder();

        String baseBranch = payload.baseRef() != null && !payload.baseRef().isBlank()
            ? payload.baseRef() : cfg.baseBranch();

        List<String> filePaths = payload.files().stream()
            .map(FileDiff::filePath)
            .filter(Objects::nonNull)
            .limit(MAX_FILES)
            .toList();

        if (!filePaths.isEmpty()) {
            sb.append("## Branch Context (base: `").append(baseBranch).append("`)\n\n");

            for (String file : filePaths) {
                // Current state of the file on the base branch
                String snapshot = gitShow(repoRoot, baseBranch, file);
                if (!snapshot.isBlank()) {
                    String[] lines = snapshot.split("\n", -1);
                    String body = lines.length > MAX_FILE_LINES
                        ? String.join("\n", Arrays.copyOf(lines, MAX_FILE_LINES)) + "\n// [FILE TRUNCATED]"
                        : snapshot;
                    sb.append("### `").append(file).append("` on `").append(baseBranch).append("`\n");
                    sb.append("```\n").append(body).append("\n```\n\n");
                }

                // Recent commit history for this file
                String log = gitLog(repoRoot, file);
                if (!log.isBlank()) {
                    sb.append("**Recent commits for `").append(file).append("`:**\n");
                    sb.append(log).append("\n\n");
                }

                if (sb.length() > MAX_CHARS) {
                    sb.append("// [BRANCH CONTEXT TRUNCATED — remaining files omitted]\n\n");
                    break;
                }
            }
        }

        // Past review comments on this PR
        if (payload.prUrl() != null && !payload.prUrl().isBlank()) {
            String comments = fetchPrComments(payload.prUrl(), cfg);
            if (!comments.isBlank()) {
                sb.append("### Existing review comments on this PR\n");
                sb.append(comments).append("\n");
            }
        }

        return sb.toString();
    }

    // -------------------------------------------------------------------------
    // Git helpers
    // -------------------------------------------------------------------------

    private static String gitShow(Path repoRoot, String ref, String file) {
        try {
            Process p = new ProcessBuilder("git", "show", ref + ":" + file)
                .directory(repoRoot.toFile()).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes());
            p.waitFor();
            return p.exitValue() == 0 ? out : "";
        } catch (Exception e) { return ""; }
    }

    private static String gitLog(Path repoRoot, String file) {
        try {
            Process p = new ProcessBuilder("git", "log", "--oneline", "-10", "--", file)
                .directory(repoRoot.toFile()).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes()).strip();
            p.waitFor();
            return p.exitValue() == 0 ? out : "";
        } catch (Exception e) { return ""; }
    }

    // -------------------------------------------------------------------------
    // PR review comment fetching
    // -------------------------------------------------------------------------

    private static String fetchPrComments(String prUrl, Config cfg) {
        try {
            Matcher gh = GH_URL.matcher(prUrl);
            if (gh.find()) return fetchGitHubComments(gh.group(1), gh.group(2), gh.group(3), cfg.githubToken());
            Matcher gl = GL_URL.matcher(prUrl);
            if (gl.find()) return fetchGitLabNotes(gl.group(1), gl.group(2), gl.group(3), cfg.gitlabToken(), cfg.gitlabHost());
            Matcher bb = BB_URL.matcher(prUrl);
            if (bb.find()) return fetchBitbucketComments(bb.group(1), bb.group(2), bb.group(3), cfg.bitbucketToken());
        } catch (Exception ignored) {}
        return "";
    }

    private static String fetchGitHubComments(String owner, String repo, String number, String token) throws Exception {
        String url = "https://api.github.com/repos/%s/%s/pulls/%s/comments".formatted(owner, repo, number);
        var req = HttpRequest.newBuilder(URI.create(url))
            .header("Accept", "application/vnd.github.v3+json");
        if (token != null) req.header("Authorization", "Bearer " + token);
        var resp = HTTP.send(req.build(), HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) return "";

        var sb = new StringBuilder();
        for (var node : MAPPER.readTree(resp.body())) {
            String path = node.path("path").asText();
            int line    = node.path("line").asInt();
            String body = node.path("body").asText();
            String user = node.path("user").path("login").asText();
            if (!body.isBlank())
                sb.append("- `%s:%d` (%s): %s\n".formatted(path, line, user, body));
        }
        return sb.toString();
    }

    private static String fetchGitLabNotes(String namespace, String project, String iid,
                                            String token, String host) throws Exception {
        String encoded = URLEncoder.encode(namespace + "/" + project, StandardCharsets.UTF_8);
        String url = "%s/api/v4/projects/%s/merge_requests/%s/notes?per_page=50".formatted(host, encoded, iid);
        var req = HttpRequest.newBuilder(URI.create(url));
        if (token != null) req.header("PRIVATE-TOKEN", token);
        var resp = HTTP.send(req.build(), HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) return "";

        var sb = new StringBuilder();
        for (var node : MAPPER.readTree(resp.body())) {
            if (node.path("system").asBoolean()) continue;
            String body = node.path("body").asText();
            String user = node.path("author").path("name").asText();
            if (!body.isBlank()) sb.append("- (%s): %s\n".formatted(user, body));
        }
        return sb.toString();
    }

    private static String fetchBitbucketComments(String workspace, String repo, String id, String token) throws Exception {
        String url = "https://api.bitbucket.org/2.0/repositories/%s/%s/pullrequests/%s/comments"
            .formatted(workspace, repo, id);
        var req = HttpRequest.newBuilder(URI.create(url)).header("Accept", "application/json");
        if (token != null) {
            String auth = "Basic " + Base64.getEncoder()
                .encodeToString(("x-token-auth:" + token).getBytes(StandardCharsets.UTF_8));
            req.header("Authorization", auth);
        }
        var resp = HTTP.send(req.build(), HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) return "";

        var sb = new StringBuilder();
        for (var node : MAPPER.readTree(resp.body()).path("values")) {
            String body = node.path("content").path("raw").asText();
            String user = node.path("user").path("display_name").asText();
            String path = node.path("inline").path("path").asText();
            int line    = node.path("inline").path("to").asInt();
            if (!body.isBlank())
                sb.append("- `%s:%d` (%s): %s\n".formatted(path.isBlank() ? "general" : path, line, user, body));
        }
        return sb.toString();
    }
}
