package com.claudereview.diff;

import java.io.IOException;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.regex.*;

public class GitLabDiff {
    private static final Pattern MR_URL = Pattern.compile(
        "/([^/]+)/([^/]+)/-/merge_requests/(\\d+)");

    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

    private static void checkStatus(HttpResponse<String> resp, String context) throws IOException {
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IOException(context + " failed (" + resp.statusCode() + "): " + resp.body());
        }
    }

    public static DiffPayload fetch(String mrUrl, String token, String gitlabHost) throws Exception {
        Matcher m = MR_URL.matcher(mrUrl);
        if (!m.find()) throw new IllegalArgumentException("Not a GitLab MR URL: " + mrUrl);

        String namespace = m.group(1), project = m.group(2), iid = m.group(3);
        String encodedPath = URLEncoder.encode(namespace + "/" + project, StandardCharsets.UTF_8);
        String apiBase = gitlabHost + "/api/v4/projects/" + encodedPath + "/merge_requests/" + iid;

        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();

        // Fetch metadata
        var metaBuilder = HttpRequest.newBuilder(URI.create(apiBase));
        if (token != null) metaBuilder.header("PRIVATE-TOKEN", token);
        var metaReq = metaBuilder.build();
        var metaResp = HTTP_CLIENT.send(metaReq, HttpResponse.BodyHandlers.ofString());
        checkStatus(metaResp, "GitLab MR metadata");
        var meta = mapper.readTree(metaResp.body());

        // Fetch unified diff
        var diffBuilder = HttpRequest.newBuilder(URI.create(apiBase + "/diffs?unidiff=true"));
        if (token != null) diffBuilder.header("PRIVATE-TOKEN", token);
        var diffReq = diffBuilder.build();
        var diffResp = HTTP_CLIENT.send(diffReq, HttpResponse.BodyHandlers.ofString());
        checkStatus(diffResp, "GitLab MR diffs");

        // GitLab returns a JSON array of diffs; concatenate raw_diff fields
        var diffsNode = mapper.readTree(diffResp.body());
        StringBuilder rawDiff = new StringBuilder();
        if (diffsNode.isArray()) {
            for (var d : diffsNode) {
                String rd = d.path("diff").asText();
                if (!rd.isBlank()) rawDiff.append(rd).append("\n");
            }
        }

        DiffPayload payload = DiffParser.parse(rawDiff.toString(), "gitlab-mr");

        return new DiffPayload(
            payload.source(), payload.files(),
            meta.path("title").asText(), meta.path("description").asText(),
            meta.path("target_branch").asText(), meta.path("source_branch").asText(),
            payload.totalAdditions(), payload.totalDeletions(), mrUrl
        );
    }
}
