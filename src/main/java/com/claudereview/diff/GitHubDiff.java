package com.claudereview.diff;

import java.net.URI;
import java.net.http.*;
import java.util.regex.*;

public class GitHubDiff {
    private static final Pattern PR_URL = Pattern.compile(
        "github\\.com/([^/]+)/([^/]+)/pull/(\\d+)");

    public static DiffPayload fetch(String prUrl, String token) throws Exception {
        Matcher m = PR_URL.matcher(prUrl);
        if (!m.find()) throw new IllegalArgumentException("Not a GitHub PR URL: " + prUrl);

        String owner = m.group(1), repo = m.group(2), number = m.group(3);
        String apiUrl = "https://api.github.com/repos/%s/%s/pulls/%s".formatted(owner, repo, number);

        HttpClient client = HttpClient.newHttpClient();

        var metaReq = HttpRequest.newBuilder(URI.create(apiUrl))
            .header("Accept", "application/vnd.github.v3+json")
            .header("Authorization", token != null ? "Bearer " + token : "")
            .build();
        var metaResp = client.send(metaReq, HttpResponse.BodyHandlers.ofString());
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var meta = mapper.readTree(metaResp.body());

        var diffReq = HttpRequest.newBuilder(URI.create(apiUrl))
            .header("Accept", "application/vnd.github.v3.diff")
            .header("Authorization", token != null ? "Bearer " + token : "")
            .build();
        var diffResp = client.send(diffReq, HttpResponse.BodyHandlers.ofString());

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
