package com.claudereview.cmd;

import com.claudereview.agent.*;
import com.claudereview.config.Config;
import com.claudereview.diff.*;
import com.claudereview.memory.*;
import com.claudereview.output.*;
import picocli.CommandLine.*;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;

@Command(name = "diff", description = "Review a local diff (staged changes or git range)")
public class DiffCommand implements Callable<Integer> {

    @Parameters(index = "0", arity = "0..1", description = "Git ref e.g. HEAD~1 or main..feature")
    private String ref;

    @Option(names = "--format", description = "Output format: markdown, json, annotations")
    private String format = "markdown";

    @Option(names = "--output", description = "Output file (- for stdout)")
    private String output;

    @Option(names = "--model", description = "Claude model to use")
    private String model;

    @Option(names = "--memory", description = "Enable memory-augmented review")
    private boolean memory;

    @Option(names = "--estimate", description = "Show cost estimate only, don't run")
    private boolean estimate;

    @Option(names = "--config", description = "Path to config file")
    private String configPath;

    @Option(names = "--files", description = "Limit review to specific files", split = ",")
    private List<String> files;

    @Override
    public Integer call() throws Exception {
        Config cfg = Config.load(configPath != null ? configPath : "claude-review.config.json");
        if (model != null) cfg.setModel(model);
        cfg.setFormat(format);
        cfg.setMemory(memory);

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

        String memoryContext = "";
        MemoryDb db = null;
        if (memory) {
            db = MemoryDb.open(repoRoot.toString(), null);
            List<String> filePaths = payload.files().stream()
                .map(f -> f.filePath()).toList();
            memoryContext = QueryAgent.query(db, filePaths);
        }

        PipelineResult result = Pipeline.run(payload, cfg, memoryContext,
            msg -> System.err.println(msg));

        if (memory && db != null) {
            IngestAgent.ingest(db, result.findings(), "local");
            db.close();
        }

        String outPath = output != null ? output : (format.equals("json") ? "-" : cfg.output());
        writeOutput(result, format, outPath);
        return 0;
    }

    private void writeOutput(PipelineResult result, String fmt, String path)
            throws Exception {
        switch (fmt) {
            case "json"        -> JsonOutput.write(result, path);
            case "annotations" -> AnnotationsOutput.write(result, path);
            default            -> MarkdownOutput.write(result, path);
        }
    }
}
