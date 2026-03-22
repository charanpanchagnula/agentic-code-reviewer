package com.claudereview.diff;

import java.net.*;
import java.net.http.*;
import java.util.regex.*;

public class GitLabDiff {
    private static final Pattern MR_URL = Pattern.compile(
        "/([^/]+)/([^/]+)/-/merge_requests/(\\d+)");

    public static DiffPayload fetch(String mrUrl, String token, String gitlabHost) throws Exception {
        Matcher m = MR_URL.matcher(mrUrl);
        if (!m.find()) throw new IllegalArgumentException("Not a GitLab MR URL: " + mrUrl);

        String namespace = m.group(1), project = m.group(2), iid = m.group(3);
        String encodedPath = URLEncoder.encode(namespace + "/" + project, "UTF-8");
        String apiBase = gitlabHost + "/api/v4/projects/" + encodedPath + "/merge_requests/" + iid;

        HttpClient client = HttpClient.newHttpClient();
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();

        // Fetch metadata
        var metaReq = HttpRequest.newBuilder(URI.create(apiBase))
            .header("PRIVATE-TOKEN", token != null ? token : "")
            .build();
        var metaResp = client.send(metaReq, HttpResponse.BodyHandlers.ofString());
        var meta = mapper.readTree(metaResp.body());

        // Fetch unified diff
        var diffReq = HttpRequest.newBuilder(URI.create(apiBase + "/diffs?unidiff=true"))
            .header("PRIVATE-TOKEN", token != null ? token : "")
            .build();
        var diffResp = client.send(diffReq, HttpResponse.BodyHandlers.ofString());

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
