package com.codereview.diff;

import com.codereview.agent.Finding;
import com.codereview.config.Config;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

/**
 * Posts review findings as inline comments to the platform where the PR lives
 * (GitHub, GitLab, or Bitbucket).
 *
 * <p>GitHub findings are batched into a single review request. GitLab and Bitbucket
 * findings are posted individually as inline discussion notes/comments.
 */
public class PrCommentPoster {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Pattern GH_URL = Pattern.compile("github\\.com/([^/]+)/([^/]+)/pull/(\\d+)");
    private static final Pattern GL_URL = Pattern.compile("/([^/]+)/([^/]+)/-/merge_requests/(\\d+)");
    private static final Pattern BB_URL = Pattern.compile("bitbucket\\.org/([^/]+)/([^/]+)/pull-requests/(\\d+)");

    /**
     * Posts {@code findings} as inline review comments on the PR identified by
     * {@code payload.prUrl()}.
     *
     * <p>Does nothing if {@code findings} is empty or the payload has no PR URL.
     *
     * @param findings the ranked findings to post
     * @param payload  the diff payload carrying the PR URL and metadata
     * @param cfg      review configuration supplying platform tokens
     * @throws Exception on network or API errors
     */
    public static void post(List<Finding> findings, DiffPayload payload, Config cfg) throws Exception {
        if (findings.isEmpty() || payload.prUrl() == null || payload.prUrl().isBlank()) return;

        String prUrl = payload.prUrl();
        Matcher gh = GH_URL.matcher(prUrl);
        if (gh.find()) { postGitHub(findings, gh.group(1), gh.group(2), gh.group(3), cfg.githubToken()); return; }
        Matcher gl = GL_URL.matcher(prUrl);
        if (gl.find()) { postGitLab(findings, gl.group(1), gl.group(2), gl.group(3), cfg.gitlabToken(), cfg.gitlabHost()); return; }
        Matcher bb = BB_URL.matcher(prUrl);
        if (bb.find()) { postBitbucket(findings, bb.group(1), bb.group(2), bb.group(3), cfg.bitbucketToken()); }
    }

    // -------------------------------------------------------------------------
    // Platform implementations
    // -------------------------------------------------------------------------

    private static void postGitHub(List<Finding> findings, String owner, String repo,
                                    String number, String token) throws Exception {
        ObjectNode body = MAPPER.createObjectNode();
        body.put("event", "COMMENT");
        ArrayNode comments = body.putArray("comments");

        for (Finding f : findings) {
            if (f.file() == null || f.line() <= 0) continue;
            ObjectNode c = comments.addObject();
            c.put("path", f.file());
            c.put("line", f.line());
            c.put("side", "RIGHT");
            c.put("body", formatComment(f));
        }
        if (comments.isEmpty()) return;

        String url = "https://api.github.com/repos/%s/%s/pulls/%s/reviews".formatted(owner, repo, number);
        var req = HttpRequest.newBuilder(URI.create(url))
            .header("Accept", "application/vnd.github.v3+json")
            .header("Authorization", "Bearer " + token)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(MAPPER.writeValueAsString(body)))
            .build();
        var resp = HttpUtil.CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
        HttpUtil.checkStatus(resp, "GitHub post review comments");
        System.err.println("[agentic-code-reviewer] Posted " + comments.size() + " comment(s) to GitHub PR #" + number);
    }

    private static void postGitLab(List<Finding> findings, String namespace, String project,
                                    String iid, String token, String host) throws Exception {
        // Fetch diff_refs needed to anchor inline comments
        String encoded = URLEncoder.encode(namespace + "/" + project, StandardCharsets.UTF_8);
        String apiBase = "%s/api/v4/projects/%s/merge_requests/%s".formatted(host, encoded, iid);

        var metaReq = HttpRequest.newBuilder(URI.create(apiBase));
        if (token != null) metaReq.header("PRIVATE-TOKEN", token);
        var metaResp = HttpUtil.CLIENT.send(metaReq.build(), HttpResponse.BodyHandlers.ofString());
        HttpUtil.checkStatus(metaResp, "GitLab MR meta for comment posting");
        var meta = MAPPER.readTree(metaResp.body());

        String baseSha  = meta.path("diff_refs").path("base_sha").asText();
        String startSha = meta.path("diff_refs").path("start_sha").asText();
        String headSha  = meta.path("diff_refs").path("head_sha").asText();

        int posted = 0;
        for (Finding f : findings) {
            if (f.file() == null) continue;
            ObjectNode body = MAPPER.createObjectNode();
            body.put("body", formatComment(f));
            if (!baseSha.isBlank() && f.line() > 0) {
                ObjectNode pos = body.putObject("position");
                pos.put("base_sha", baseSha);
                pos.put("start_sha", startSha);
                pos.put("head_sha", headSha);
                pos.put("position_type", "text");
                pos.put("new_path", f.file());
                pos.put("new_line", f.line());
            }
            var reqBuilder = HttpRequest.newBuilder(URI.create(apiBase + "/discussions"))
                .header("Content-Type", "application/json");
            if (token != null) reqBuilder.header("PRIVATE-TOKEN", token);
            reqBuilder.POST(HttpRequest.BodyPublishers.ofString(MAPPER.writeValueAsString(body)));
            var resp = HttpUtil.CLIENT.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) posted++;
        }
        System.err.println("[agentic-code-reviewer] Posted " + posted + " comment(s) to GitLab MR !" + iid);
    }

    private static void postBitbucket(List<Finding> findings, String workspace, String repo,
                                       String id, String token) throws Exception {
        String url = "https://api.bitbucket.org/2.0/repositories/%s/%s/pullrequests/%s/comments"
            .formatted(workspace, repo, id);
        String auth = token != null
            ? "Basic " + Base64.getEncoder().encodeToString(("x-token-auth:" + token).getBytes(StandardCharsets.UTF_8))
            : null;

        int posted = 0;
        for (Finding f : findings) {
            if (f.file() == null) continue;
            ObjectNode body = MAPPER.createObjectNode();
            body.putObject("content").put("raw", formatComment(f));
            if (f.line() > 0) body.putObject("inline").put("path", f.file()).put("to", f.line());

            var reqBuilder = HttpRequest.newBuilder(URI.create(url))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(MAPPER.writeValueAsString(body)));
            if (auth != null) reqBuilder.header("Authorization", auth);
            var resp = HttpUtil.CLIENT.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) posted++;
        }
        System.err.println("[agentic-code-reviewer] Posted " + posted + " comment(s) to Bitbucket PR #" + id);
    }

    // -------------------------------------------------------------------------
    // Comment formatting
    // -------------------------------------------------------------------------

    private static String formatComment(Finding f) {
        String severity = f.severity() != null ? f.severity().name().toLowerCase() : "?";
        String category = f.category() != null ? f.category().getValue() : "?";
        var sb = new StringBuilder();
        sb.append("**[%s/%s]** %s".formatted(severity, category, f.description()));
        if (f.suggestedFix() != null && !f.suggestedFix().isBlank())
            sb.append("\n\n**Suggested fix:** ").append(f.suggestedFix());
        if (f.codeSnippet() != null && !f.codeSnippet().isBlank())
            sb.append("\n\n```\n").append(f.codeSnippet()).append("\n```");
        sb.append("\n\n*Confidence: %.0f%% · agentic-code-reviewer*".formatted(f.confidence() * 100));
        return sb.toString();
    }
}
