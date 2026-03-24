package com.codereview.diff;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.util.Base64;
import java.util.regex.*;

/**
 * Fetches a pull-request diff and metadata from the Bitbucket Cloud REST API.
 */
public class BitbucketDiff {
    private static final Pattern PR_URL = Pattern.compile(
        "bitbucket\\.org/([^/]+)/([^/]+)/pull-requests/(\\d+)");

    /**
     * Fetches and parses a Bitbucket Cloud pull request.
     *
     * @param prUrl the full Bitbucket PR URL
     *              (e.g. {@code https://bitbucket.org/workspace/repo/pull-requests/7})
     * @param token optional Bitbucket access token used for Basic auth; pass {@code null}
     *              for public repositories
     * @return the parsed diff payload enriched with PR title, description, and branch refs
     * @throws Exception on network errors, non-2xx responses, or unrecognised URL format
     */
    public static DiffPayload fetch(String prUrl, String token) throws Exception {
        Matcher m = PR_URL.matcher(prUrl);
        if (!m.find()) throw new IllegalArgumentException("Not a Bitbucket PR URL: " + prUrl);

        String workspace = m.group(1), slug = m.group(2), id = m.group(3);
        String metaUrl = "https://api.bitbucket.org/2.0/repositories/%s/%s/pullrequests/%s"
            .formatted(workspace, slug, id);
        String diffUrl = metaUrl + "/diff";

        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();

        var metaBuilder = HttpRequest.newBuilder(URI.create(metaUrl))
            .header("Accept", "application/json");
        if (token != null) {
            String auth = "Basic " + Base64.getEncoder().encodeToString(("x-token-auth:" + token).getBytes());
            metaBuilder.header("Authorization", auth);
        }
        var metaReq = metaBuilder.build();
        var metaResp = HttpUtil.CLIENT.send(metaReq, HttpResponse.BodyHandlers.ofString());
        HttpUtil.checkStatus(metaResp, "Bitbucket PR metadata");
        var meta = mapper.readTree(metaResp.body());

        var diffBuilder = HttpRequest.newBuilder(URI.create(diffUrl));
        if (token != null) {
            String auth = "Basic " + Base64.getEncoder().encodeToString(("x-token-auth:" + token).getBytes());
            diffBuilder.header("Authorization", auth);
        }
        var diffReq = diffBuilder.build();
        var diffResp = HttpUtil.CLIENT.send(diffReq, HttpResponse.BodyHandlers.ofString());
        HttpUtil.checkStatus(diffResp, "Bitbucket PR diff");

        DiffPayload payload = DiffParser.parse(diffResp.body(), "bitbucket-pr");

        return new DiffPayload(
            payload.source(), payload.files(),
            meta.path("title").asText(), meta.path("description").asText(),
            meta.path("destination").path("branch").path("name").asText(),
            meta.path("source").path("branch").path("name").asText(),
            payload.totalAdditions(), payload.totalDeletions(), prUrl
        );
    }
}
