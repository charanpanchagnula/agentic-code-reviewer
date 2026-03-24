package com.codereview.cmd;

import com.codereview.agent.ModelFactory;
import com.codereview.agent.Pipeline;
import com.codereview.agent.PipelineResult;
import dev.langchain4j.model.chat.ChatLanguageModel;
import com.codereview.config.Config;
import com.codereview.diff.DiffPayload;
import com.codereview.memory.ConsolidationAgent;
import com.codereview.memory.IngestAgent;
import com.codereview.memory.MemoryDb;
import com.codereview.memory.QueryAgent;
import com.codereview.output.AnnotationsOutput;
import com.codereview.output.JsonOutput;
import com.codereview.output.MarkdownOutput;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.function.Consumer;

/**
 * Shared execution logic used by both {@link DiffCommand} and {@link PrCommand}: wires
 * memory context retrieval, pipeline execution, memory ingestion, and output writing.
 */
public class ReviewRunner {

    /**
     * Runs the review pipeline, optionally loading and updating memory context.
     *
     * @param payload  the diff to review
     * @param cfg      the review configuration
     * @param prRef    a label identifying this review (PR URL or {@code "local"})
     * @param repoRoot the local repository root used for memory database storage
     * @param log      consumer for progress log messages
     * @return the final ranked pipeline result
     * @throws Exception on LLM, database, or I/O errors
     */
    public static PipelineResult run(DiffPayload payload, Config cfg,
                                      String prRef, Path repoRoot,
                                      Consumer<String> log) throws Exception {
        String memoryContext = "";
        PipelineResult result;
        if (cfg.memory()) {
            try (MemoryDb db = MemoryDb.open(repoRoot.toString(), null)) {
                List<String> filePaths = payload.files().stream().map(f -> f.filePath()).toList();
                memoryContext = QueryAgent.query(db, filePaths);
                List<MemoryDb.FindingRecord> knownRecords = db.getFindingsForFiles(filePaths);
                Set<String> knownKeys = knownRecords.stream()
                    .map(r -> r.file() + ":" + r.line() + ":" + r.category())
                    .collect(Collectors.toSet());
                result = Pipeline.run(payload, cfg, memoryContext, knownKeys, log);
                IngestAgent.ingest(db, result.findings(), prRef);
                ChatLanguageModel model = ModelFactory.create(cfg);
                ConsolidationAgent.consolidate(db, cfg, model);
            }
        } else {
            result = Pipeline.run(payload, cfg, memoryContext, Set.of(), log);
        }
        return result;
    }

    /**
     * Writes {@code result} using the specified output format.
     *
     * @param result the pipeline result to write
     * @param fmt    the format string: {@code "json"}, {@code "annotations"}, or
     *               anything else for Markdown
     * @param path   output file path, or {@code "-"} for stdout
     * @throws Exception on serialisation or I/O errors
     */
    public static void writeOutput(PipelineResult result, String fmt, String path) throws Exception {
        switch (fmt) {
            case "json"        -> JsonOutput.write(result, path);
            case "annotations" -> AnnotationsOutput.write(result, path);
            default            -> MarkdownOutput.write(result, path);
        }
    }
}
