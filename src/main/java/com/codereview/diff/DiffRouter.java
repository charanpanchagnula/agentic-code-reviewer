package com.codereview.diff;

import com.codereview.config.Config;
import java.nio.file.Path;

/**
 * Routes a PR/MR URL or bare PR number to the appropriate platform client
 * ({@link GitHubDiff}, {@link GitLabDiff}, or {@link BitbucketDiff}).
 */
public class DiffRouter {
    /**
     * The hosting platform inferred from a PR URL or number.
     */
    public enum Platform { GITHUB, GITLAB, BITBUCKET, NUMBER }

    /**
     * Detects the hosting platform from a URL or bare PR number.
     *
     * <p>Bare integers are classified as {@link Platform#NUMBER}; URLs are matched by
     * hostname. Defaults to {@link Platform#GITHUB} for unrecognised URLs.
     *
     * @param urlOrNumber a PR/MR URL or a bare integer PR number
     * @return the inferred platform
     */
    public static Platform detect(String urlOrNumber) {
        if (urlOrNumber.matches("\\d+")) return Platform.NUMBER;
        if (urlOrNumber.contains("github.com")) return Platform.GITHUB;
        if (urlOrNumber.contains("gitlab.com") || urlOrNumber.contains("/-/merge_requests"))
            return Platform.GITLAB;
        if (urlOrNumber.contains("bitbucket.org")) return Platform.BITBUCKET;
        return Platform.GITHUB; // default
    }

    /**
     * Fetches a {@link DiffPayload} for the given PR URL or number.
     *
     * <p>Bare numbers are resolved to a full URL using the repo's {@code origin} remote.
     *
     * @param urlOrNumber a PR/MR URL or a bare PR number
     * @param cfg         review configuration supplying platform tokens
     * @param repoRoot    path to the local git repository (used to resolve bare numbers)
     * @return the fetched and parsed diff payload
     * @throws Exception on network errors, API failures, or unrecognised URL format
     */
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
