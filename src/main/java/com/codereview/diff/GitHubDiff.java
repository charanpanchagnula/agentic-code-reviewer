package com.codereview.diff;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.util.regex.*;

/**
 * Fetches a pull-request diff and metadata from the GitHub REST API.
 */
public class GitHubDiff {
    private static final Pattern PR_URL = Pattern.compile(
        "github\\.com/([^/]+)/([^/]+)/pull/(\\d+)");

    /**
     * Fetches and parses a GitHub pull request.
     *
     * @param prUrl the full GitHub PR URL (e.g.
     *              {@code https://github.com/owner/repo/pull/123})
     * @param token optional GitHub personal access token; pass {@code null} for public repos
     * @return the parsed diff payload enriched with PR title, description, and branch refs
     * @throws Exception on network errors, non-2xx responses, or unrecognised URL format
     */
    public static DiffPayload fetch(String prUrl, String token) throws Exception {
        Matcher m = PR_URL.matcher(prUrl);
        if (!m.find()) throw new IllegalArgumentException("Not a GitHub PR URL: " + prUrl);

        String owner = m.group(1), repo = m.group(2), number = m.group(3);
        String apiUrl = "https://api.github.com/repos/%s/%s/pulls/%s".formatted(owner, repo, number);

        var metaBuilder = HttpRequest.newBuilder(URI.create(apiUrl))
            .header("Accept", "application/vnd.github.v3+json");
        if (token != null) metaBuilder.header("Authorization", "Bearer " + token);
        var metaReq = metaBuilder.build();
        var metaResp = HttpUtil.CLIENT.send(metaReq, HttpResponse.BodyHandlers.ofString());
        HttpUtil.checkStatus(metaResp, "GitHub PR metadata");
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var meta = mapper.readTree(metaResp.body());

        var diffBuilder = HttpRequest.newBuilder(URI.create(apiUrl))
            .header("Accept", "application/vnd.github.v3.diff");
        if (token != null) diffBuilder.header("Authorization", "Bearer " + token);
        var diffReq = diffBuilder.build();
        var diffResp = HttpUtil.CLIENT.send(diffReq, HttpResponse.BodyHandlers.ofString());
        HttpUtil.checkStatus(diffResp, "GitHub PR diff");

        DiffPayload payload = DiffParser.parse(diffResp.body(), "github-pr");

        return new DiffPayload(
            payload.source(), payload.files(),
            meta.path("title").asText(), meta.path("body").asText(),
            meta.path("base").path("ref").asText(),
            meta.path("head").path("ref").asText(),
            payload.totalAdditions(), payload.totalDeletions(), prUrl
        );
    }
}
