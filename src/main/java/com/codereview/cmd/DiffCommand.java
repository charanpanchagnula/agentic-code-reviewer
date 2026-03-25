package com.codereview.cmd;

import com.codereview.agent.Pipeline;
import com.codereview.agent.PipelineResult;
import com.codereview.config.Config;
import com.codereview.diff.DiffPayload;
import com.codereview.diff.LocalDiff;
import com.codereview.memory.MemoryDb;
import picocli.CommandLine.*;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;

@Command(name = "diff", description = "Review a local diff (staged changes or git range)")
/**
 * Subcommand that reviews a local git diff (staged changes, a git ref range, or specific
 * files).
 */
public class DiffCommand implements Callable<Integer> {

    @Parameters(index = "0", arity = "0..1", description = "Git ref e.g. HEAD~1 or main..feature")
    private String ref;

    @Option(names = "--format", description = "Output format: markdown, json, annotations")
    private String format = "markdown";

    @Option(names = "--output", description = "Output file (- for stdout)")
    private String output;

    @Option(names = "--provider", description = "LLM provider: anthropic (default), openai, google")
    private String provider;

    @Option(names = "--model", description = "Model name for the chosen provider")
    private String model;

    @Option(names = "--memory", description = "Enable memory-augmented review")
    private boolean memory;

    @Option(names = "--estimate", description = "Show cost estimate only, don't run")
    private boolean estimate;

    @Option(names = "--config", description = "Path to config file")
    private String configPath;

    @Option(names = "--files", description = "Limit review to specific files", split = ",")
    private List<String> files;

    @Option(names = "--profile", description = "Review profile: strict, balanced (default), lenient")
    private String profile;

    @Option(names = "--base-branch", description = "Base branch for branch-context gathering (default: main)")
    private String baseBranch;

    @Option(names = "--incremental", description = "Skip files reviewed within the last 24 hours (requires --memory)")
    private boolean incremental;

    @Option(names = "--dismiss", description = "Mark a finding ID as false positive (use finding id from review output)")
    private String dismissId;

    /**
     * Executes the diff review: obtains the diff from the local repo, optionally estimates
     * cost, runs the pipeline, and writes output.
     *
     * @return exit code ({@code 0} on success)
     * @throws Exception on git subprocess, API, or I/O errors
     */
    @Override
    public Integer call() throws Exception {
        if (dismissId != null) {
            Path repoRoot = Path.of(System.getProperty("user.dir"));
            try (MemoryDb db = MemoryDb.open(repoRoot.toString(), null)) {
                db.recordFalsePositive("unknown", "unknown", dismissId);
                System.out.println("Dismissed finding " + dismissId + " as false positive.");
            }
            return 0;
        }

        Config cfg = Config.load(configPath != null ? configPath : "agentic-code-reviewer.config.json");
        if (provider != null) cfg.setProvider(provider);
        if (model != null) cfg.setModel(model);
        if (profile != null) cfg.setProfile(profile);
        if (baseBranch != null) cfg.setBaseBranch(baseBranch);
        cfg.setFormat(format);
        cfg.setMemory(memory);
        cfg.setIncremental(incremental);

        Path repoRoot = Path.of(System.getProperty("user.dir"));
        DiffPayload payload;
        if (ref != null) {
            payload = LocalDiff.range(repoRoot, ref);
        } else if (files != null && !files.isEmpty()) {
            payload = LocalDiff.stagedFiles(repoRoot, files);
        } else {
            payload = LocalDiff.staged(repoRoot);
        }

        if (estimate) {
            double est = Pipeline.computeCost(
                payload.files().size() * 500 * (cfg.agents() + 2),
                cfg.agents() * 800, cfg.model());
            System.out.printf("Estimated cost: $%.4f%n", est);
            return 0;
        }

        cfg.validate();

        String outPath = output != null ? output : (format.equals("json") ? "-" : cfg.output());
        PipelineResult result = ReviewRunner.run(payload, cfg, "local", repoRoot,
            msg -> System.err.println(msg));
        ReviewRunner.writeOutput(result, format, outPath);
        return 0;
    }
}
