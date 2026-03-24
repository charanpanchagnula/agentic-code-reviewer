package com.codereview.cmd;

import com.codereview.agent.Pipeline;
import com.codereview.agent.PipelineResult;
import com.codereview.config.Config;
import com.codereview.diff.DiffPayload;
import com.codereview.diff.DiffRouter;
import picocli.CommandLine.*;
import java.nio.file.Path;
import java.util.concurrent.Callable;

@Command(name = "pr", description = "Review a pull request (GitHub, GitLab, Bitbucket)")
/**
 * Subcommand that reviews a remote pull or merge request (GitHub, GitLab, or Bitbucket).
 */
public class PrCommand implements Callable<Integer> {

    @Parameters(index = "0", description = "PR URL or PR number")
    private String prRef;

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

    /**
     * Executes the PR review: fetches the diff, optionally estimates cost, runs the
     * pipeline, and writes output.
     *
     * @return exit code ({@code 0} on success)
     * @throws Exception on network, API, or I/O errors
     */
    @Override
    public Integer call() throws Exception {
        Config cfg = Config.load(configPath != null ? configPath : "agentic-code-reviewer.config.json");
        if (provider != null) cfg.setProvider(provider);
        if (model != null) cfg.setModel(model);
        cfg.setFormat(format);
        cfg.setMemory(memory);

        Path repoRoot = Path.of(System.getProperty("user.dir"));
        DiffPayload payload = DiffRouter.fetch(prRef, cfg, repoRoot);

        if (estimate) {
            double est = Pipeline.computeCost(
                payload.files().size() * 500 * (cfg.agents() + 2),
                cfg.agents() * 800, cfg.model());
            System.out.printf("Estimated cost: $%.4f%n", est);
            return 0;
        }

        cfg.validate();

        String outPath = output != null ? output : (format.equals("json") ? "-" : cfg.output());
        PipelineResult result = ReviewRunner.run(payload, cfg, prRef, repoRoot,
            msg -> System.err.println(msg));
        ReviewRunner.writeOutput(result, format, outPath);
        return 0;
    }
}
