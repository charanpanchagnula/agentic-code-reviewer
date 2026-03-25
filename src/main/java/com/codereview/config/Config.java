package com.codereview.config;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.codereview.agent.FocusArea;
import java.io.File;
import java.util.List;

/**
 * Holds all review configuration, loaded from an optional JSON file and overridden by
 * environment variables and CLI flags.
 *
 * <p>Loading precedence (highest wins): environment variables → path-specific config file
 * → global {@code ~/.agentic-code-reviewer.json}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class Config {
    private int agents = 4;
    private List<FocusArea> focus = List.of(FocusArea.values());
    private String provider = "anthropic";
    private String model = "claude-haiku-4-5-20251001";
    @JsonProperty("confidence_threshold") private double confidenceThreshold = 0.80;
    private String output = "REVIEW.md";
    @JsonProperty("max_tokens_per_agent") private int maxTokensPerAgent = 4000;
    @JsonProperty("github_token") private String githubToken;
    @JsonProperty("gitlab_token") private String gitlabToken;
    @JsonProperty("gitlab_host") private String gitlabHost = "https://gitlab.com";
    @JsonProperty("bitbucket_token") private String bitbucketToken;
    @JsonProperty("concurrent_agents") private int concurrentAgents = 3;
    private String profile = "balanced";
    @JsonProperty("base_branch") private String baseBranch = "main";

    // Runtime-only fields (not persisted in config file)
    @JsonIgnore private String format = "markdown";
    @JsonIgnore private boolean verbose = false;
    @JsonIgnore private boolean memory = false;
    @JsonIgnore private boolean incremental = false;

    /**
     * Returns a new {@code Config} populated entirely with default values.
     *
     * @return a default configuration instance
     */
    public static Config defaults() { return new Config(); }

    /**
     * Loads configuration by merging defaults, the optional global file
     * ({@code ~/.agentic-code-reviewer.json}), the given path-specific file, and environment
     * variables.
     *
     * @param path path to the project-level config file (ignored if it does not exist)
     * @return the merged configuration
     */
    public static Config load(String path) {
        Config cfg = defaults();

        // 1. Global config as baseline
        String home = System.getProperty("user.home");
        if (home != null) {
            var global = new java.io.File(home, ".agentic-code-reviewer.json");
            if (global.exists()) {
                try {
                    new ObjectMapper().readerForUpdating(cfg).readValue(global);
                } catch (Exception e) {
                    System.err.println("[agentic-code-reviewer] Warning: could not parse ~/.agentic-code-reviewer.json: " + e.getMessage());
                }
            }
        }

        // 2. Path-specific config overrides global
        try {
            var file = new java.io.File(path);
            if (file.exists()) {
                new ObjectMapper().readerForUpdating(cfg).readValue(file);
            }
        } catch (Exception e) {
            System.err.println("[agentic-code-reviewer] Warning: could not parse config " + path + ": " + e.getMessage());
        }

        // 3. Env vars always win
        applyEnv(cfg);
        return cfg;
    }

    private static void applyEnv(Config cfg) {
        String gh = System.getenv("GITHUB_TOKEN");
        if (gh != null) cfg.githubToken = gh;
        String gl = System.getenv("GITLAB_TOKEN");
        if (gl != null) cfg.gitlabToken = gl;
        String bb = System.getenv("BITBUCKET_TOKEN");
        if (bb != null) cfg.bitbucketToken = bb;
    }

    /**
     * Validates the configuration, throwing if any field is out of range.
     *
     * @throws IllegalArgumentException if {@code agents} is outside the range 1–10
     */
    public void validate() {
        if (agents < 1 || agents > 10)
            throw new IllegalArgumentException("agents must be 1–10");
        if (!List.of("strict", "balanced", "lenient").contains(profile))
            throw new IllegalArgumentException("profile must be strict, balanced, or lenient");
        // API key presence is checked by ModelFactory when the model is created
    }

    /**
     * Returns the effective confidence threshold after applying the active profile.
     * {@code strict} lowers the bar (more findings), {@code lenient} raises it.
     *
     * @return adjusted confidence threshold in the range [0, 1]
     */
    public double effectiveConfidenceThreshold() {
        return switch (profile) {
            case "strict"  -> Math.max(0.0, confidenceThreshold - 0.15);
            case "lenient" -> Math.min(1.0, confidenceThreshold + 0.10);
            default        -> confidenceThreshold;
        };
    }

    /**
     * Returns a brief instruction line injected into agent prompts to express the
     * active review profile. Returns an empty string for {@code balanced}.
     *
     * @return profile context string for prompt injection
     */
    public String profileContext() {
        return switch (profile) {
            case "strict"  -> "## Review Profile: Strict\nBe thorough. Flag anything that could realistically be a problem, even under uncertainty. Prefer false positives over missed issues.\n";
            case "lenient" -> "## Review Profile: Lenient\nFocus only on clear, high-confidence issues. Skip minor concerns, style observations, and uncertain findings.\n";
            default        -> "";
        };
    }

    // Getters

    /** @return number of parallel finder agents to run */
    public int agents() { return agents; }

    /** @return the focus areas to review */
    public List<FocusArea> focus() { return focus; }

    /** @return the LLM provider identifier (e.g. {@code "anthropic"}) */
    public String provider() { return provider; }

    /** @return the model name used for all agents */
    public String model() { return model; }

    /** @return minimum confidence score (0–1) for a finding to be accepted */
    public double confidenceThreshold() { return confidenceThreshold; }

    /** @return default output file path */
    public String output() { return output; }

    /** @return maximum output tokens per agent LLM call */
    public int maxTokensPerAgent() { return maxTokensPerAgent; }

    /** @return GitHub personal access token, or {@code null} if not set */
    public String githubToken() { return githubToken; }

    /** @return GitLab private access token, or {@code null} if not set */
    public String gitlabToken() { return gitlabToken; }

    /** @return GitLab host base URL (defaults to {@code "https://gitlab.com"}) */
    public String gitlabHost() { return gitlabHost; }

    /** @return Bitbucket access token, or {@code null} if not set */
    public String bitbucketToken() { return bitbucketToken; }

    /** @return maximum number of agent LLM calls allowed to run concurrently */
    public int concurrentAgents() { return concurrentAgents; }

    /** @return the review profile: {@code "strict"}, {@code "balanced"}, or {@code "lenient"} */
    public String profile() { return profile; }

    /** @return the base branch name used for branch-context git operations */
    public String baseBranch() { return baseBranch; }

    /** @return the output format (e.g. {@code "markdown"}, {@code "json"}, {@code "annotations"}) */
    public String format() { return format; }

    /** @return {@code true} if verbose progress logging is enabled */
    public boolean verbose() { return verbose; }

    /** @return {@code true} if memory-augmented review is enabled */
    public boolean memory() { return memory; }

    /** @return {@code true} if incremental mode is enabled (skip recently reviewed files) */
    public boolean incremental() { return incremental; }

    // Setters for CLI flag injection

    /**
     * Sets the output format.
     *
     * @param f the format string (e.g. {@code "markdown"})
     */
    public void setFormat(String f) { this.format = f; }

    /**
     * Enables or disables verbose progress logging.
     *
     * @param v {@code true} to enable verbose output
     */
    public void setVerbose(boolean v) { this.verbose = v; }

    /**
     * Enables or disables memory-augmented review.
     *
     * @param m {@code true} to enable memory
     */
    public void setMemory(boolean m) { this.memory = m; }

    /**
     * Sets the review profile.
     *
     * @param p the profile: {@code "strict"}, {@code "balanced"}, or {@code "lenient"}
     */
    public void setProfile(String p) { this.profile = p; }

    /**
     * Sets the base branch name for branch-context gathering.
     *
     * @param b the branch name (e.g. {@code "main"})
     */
    public void setBaseBranch(String b) { this.baseBranch = b; }

    /**
     * Enables or disables incremental review mode.
     *
     * @param i {@code true} to skip files reviewed within the last 24 hours
     */
    public void setIncremental(boolean i) { this.incremental = i; }

    /**
     * Overrides the LLM provider.
     *
     * @param p the provider identifier (e.g. {@code "openai"})
     */
    public void setProvider(String p) { this.provider = p; }

    /**
     * Overrides the model name.
     *
     * @param m the model identifier
     */
    public void setModel(String m) { this.model = m; }

    /**
     * Overrides the active focus areas.
     *
     * @param f the list of focus areas to use
     */
    public void setFocus(List<FocusArea> f) { this.focus = f; }

    /**
     * Overrides the number of parallel finder agents.
     *
     * @param a the agent count (1–10)
     */
    public void setAgents(int a) { this.agents = a; }
}
