package com.claudereview.diff;

import com.claudereview.config.Config;
import java.nio.file.Path;

public class DiffRouter {
    public enum Platform { GITHUB, GITLAB, BITBUCKET, NUMBER }

    public static Platform detect(String urlOrNumber) {
        if (urlOrNumber.matches("\\d+")) return Platform.NUMBER;
        if (urlOrNumber.contains("github.com")) return Platform.GITHUB;
        if (urlOrNumber.contains("gitlab.com") || urlOrNumber.contains("/-/merge_requests"))
            return Platform.GITLAB;
        if (urlOrNumber.contains("bitbucket.org")) return Platform.BITBUCKET;
        return Platform.GITHUB; // default
    }

    public static DiffPayload fetch(String urlOrNumber, Config cfg, Path repoRoot) throws Exception {
        Platform p = detect(urlOrNumber);
        if (p == Platform.NUMBER) {
            String remote = LocalDiff.remoteUrl(repoRoot);
            urlOrNumber = buildUrl(remote, urlOrNumber);
            p = detect(urlOrNumber);
        }
        return switch (p) {
            case GITHUB    -> GitHubDiff.fetch(urlOrNumber, cfg.githubToken());
            case GITLAB    -> GitLabDiff.fetch(urlOrNumber, cfg.gitlabToken(), cfg.gitlabHost());
            case BITBUCKET -> BitbucketDiff.fetch(urlOrNumber, cfg.bitbucketToken());
            default        -> throw new IllegalArgumentException("Unknown platform: " + urlOrNumber);
        };
    }

    private static String buildUrl(String remote, String number) {
        remote = remote.replaceAll("^git@github\\.com:", "https://github.com/")
                       .replaceAll("\\.git$", "");
        if (remote.contains("github.com")) return remote + "/pull/" + number;
        if (remote.contains("gitlab.com")) return remote + "/-/merge_requests/" + number;
        return remote + "/pull-requests/" + number;
    }
}
