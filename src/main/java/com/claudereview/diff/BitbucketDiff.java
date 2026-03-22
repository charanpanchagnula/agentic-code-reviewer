package com.claudereview.diff;

import java.net.URI;
import java.net.http.*;
import java.util.Base64;
import java.util.regex.*;

public class BitbucketDiff {
    private static final Pattern PR_URL = Pattern.compile(
        "bitbucket\\.org/([^/]+)/([^/]+)/pull-requests/(\\d+)");

    public static DiffPayload fetch(String prUrl, String token) throws Exception {
        Matcher m = PR_URL.matcher(prUrl);
        if (!m.find()) throw new IllegalArgumentException("Not a Bitbucket PR URL: " + prUrl);

        String workspace = m.group(1), slug = m.group(2), id = m.group(3);
        String metaUrl = "https://api.bitbucket.org/2.0/repositories/%s/%s/pullrequests/%s"
            .formatted(workspace, slug, id);
        String diffUrl = metaUrl + "/diff";

        HttpClient client = HttpClient.newHttpClient();
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();

        String auth = token != null
            ? "Basic " + Base64.getEncoder().encodeToString(("x-token-auth:" + token).getBytes())
            : "";

        var metaReq = HttpRequest.newBuilder(URI.create(metaUrl))
            .header("Authorization", auth)
            .header("Accept", "application/json")
            .build();
        var metaResp = client.send(metaReq, HttpResponse.BodyHandlers.ofString());
        var meta = mapper.readTree(metaResp.body());

        var diffReq = HttpRequest.newBuilder(URI.create(diffUrl))
            .header("Authorization", auth)
            .build();
        var diffResp = client.send(diffReq, HttpResponse.BodyHandlers.ofString());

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
