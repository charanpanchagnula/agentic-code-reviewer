package com.claudereview.diff;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.util.regex.*;

public class GitHubDiff {
    private static final Pattern PR_URL = Pattern.compile(
        "github\\.com/([^/]+)/([^/]+)/pull/(\\d+)");

    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

    private static void checkStatus(HttpResponse<String> resp, String context) throws IOException {
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IOException(context + " failed (" + resp.statusCode() + "): " + resp.body());
        }
    }

    public static DiffPayload fetch(String prUrl, String token) throws Exception {
        Matcher m = PR_URL.matcher(prUrl);
        if (!m.find()) throw new IllegalArgumentException("Not a GitHub PR URL: " + prUrl);

        String owner = m.group(1), repo = m.group(2), number = m.group(3);
        String apiUrl = "https://api.github.com/repos/%s/%s/pulls/%s".formatted(owner, repo, number);

        var metaBuilder = HttpRequest.newBuilder(URI.create(apiUrl))
            .header("Accept", "application/vnd.github.v3+json");
        if (token != null) metaBuilder.header("Authorization", "Bearer " + token);
        var metaReq = metaBuilder.build();
        var metaResp = HTTP_CLIENT.send(metaReq, HttpResponse.BodyHandlers.ofString());
        checkStatus(metaResp, "GitHub PR metadata");
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var meta = mapper.readTree(metaResp.body());

        var diffBuilder = HttpRequest.newBuilder(URI.create(apiUrl))
            .header("Accept", "application/vnd.github.v3.diff");
        if (token != null) diffBuilder.header("Authorization", "Bearer " + token);
        var diffReq = diffBuilder.build();
        var diffResp = HTTP_CLIENT.send(diffReq, HttpResponse.BodyHandlers.ofString());
        checkStatus(diffResp, "GitHub PR diff");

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
