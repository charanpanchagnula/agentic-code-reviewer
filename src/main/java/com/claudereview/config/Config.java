package com.claudereview.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.claudereview.agent.FocusArea;
import java.io.File;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class Config {
    private int agents = 4;
    private List<FocusArea> focus = List.of(FocusArea.values());
    private String model = "claude-haiku-4-5-20251001";
    @JsonProperty("confidence_threshold") private double confidenceThreshold = 0.80;
    private String output = "REVIEW.md";
    @JsonProperty("max_tokens_per_agent") private int maxTokensPerAgent = 4000;
    @JsonProperty("max_cost_usd") private double maxCostUsd = 0;
    @JsonProperty("github_token") private String githubToken;
    @JsonProperty("gitlab_token") private String gitlabToken;
    @JsonProperty("gitlab_host") private String gitlabHost = "https://gitlab.com";
    @JsonProperty("bitbucket_token") private String bitbucketToken;
    @JsonProperty("concurrent_agents") private int concurrentAgents = 3;

    // Runtime-only (not from JSON)
    private transient String format = "markdown";
    private transient boolean verbose = false;
    private transient boolean memory = false;

    public static Config defaults() { return new Config(); }

    public static Config load(String path) {
        Config cfg = defaults();
        try {
            var file = new File(path);
            if (file.exists()) {
                new ObjectMapper().readerForUpdating(cfg).readValue(file);
            }
        } catch (Exception ignored) {}

        // Global config merge
        String home = System.getProperty("user.home");
        if (home != null) {
            try {
                var global = new File(home, ".claude-review.json");
                if (global.exists()) new ObjectMapper().readerForUpdating(cfg).readValue(global);
            } catch (Exception ignored) {}
        }

        // Env overrides
        applyEnv(cfg);
        return cfg;
    }

    private static void applyEnv(Config cfg) {
        String gh = System.getenv("GITHUB_TOKEN");
        if (gh != null && cfg.githubToken == null) cfg.githubToken = gh;
        String gl = System.getenv("GITLAB_TOKEN");
        if (gl != null && cfg.gitlabToken == null) cfg.gitlabToken = gl;
        String bb = System.getenv("BITBUCKET_TOKEN");
        if (bb != null && cfg.bitbucketToken == null) cfg.bitbucketToken = bb;
    }

    public void validate() {
        if (System.getenv("ANTHROPIC_API_KEY") == null)
            throw new IllegalStateException("ANTHROPIC_API_KEY is not set");
        if (agents < 1 || agents > 10)
            throw new IllegalArgumentException("agents must be 1–10");
    }

    // Getters
    public int agents() { return agents; }
    public List<FocusArea> focus() { return focus.isEmpty() ? List.of(FocusArea.values()) : focus; }
    public String model() { return model; }
    public double confidenceThreshold() { return confidenceThreshold; }
    public String output() { return output; }
    public int maxTokensPerAgent() { return maxTokensPerAgent; }
    public double maxCostUsd() { return maxCostUsd; }
    public String githubToken() { return githubToken; }
    public String gitlabToken() { return gitlabToken; }
    public String gitlabHost() { return gitlabHost; }
    public String bitbucketToken() { return bitbucketToken; }
    public int concurrentAgents() { return concurrentAgents; }
    public String format() { return format; }
    public boolean verbose() { return verbose; }
    public boolean memory() { return memory; }

    // Setters for CLI flag injection
    public void setFormat(String f) { this.format = f; }
    public void setVerbose(boolean v) { this.verbose = v; }
    public void setMemory(boolean m) { this.memory = m; }
    public void setModel(String m) { this.model = m; }
    public void setFocus(List<FocusArea> f) { this.focus = f; }
    public void setAgents(int a) { this.agents = a; }
}
