package com.codereview.cmd;

import com.codereview.agent.*;
import com.codereview.config.Config;
import com.codereview.diff.DiffPayload;
import com.codereview.diff.FileDiff;
import com.codereview.memory.*;
import com.codereview.output.*;
import dev.langchain4j.model.chat.ChatLanguageModel;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Shared execution logic used by both {@link DiffCommand} and {@link PrCommand}: wires
 * incremental filtering, PR summarization, branch-context gathering, memory retrieval,
 * pipeline execution, memory ingestion, and output writing.
 */
public class ReviewRunner {

    /**
     * Runs the full review pipeline for the given diff payload.
     *
     * <p>Steps:
     * <ol>
     *   <li>Incremental filtering — skips files reviewed within the last 24 h (requires memory)</li>
     *   <li>PR summarization — injects intent context into finder prompts</li>
     *   <li>Branch context — injects base-branch file snapshots, commit history, and past comments</li>
     *   <li>Memory context — injects known findings and cross-PR insights (when {@code --memory})</li>
     *   <li>Pipeline — parallel finders → verifier → ranker</li>
     *   <li>Memory ingestion + consolidation (when {@code --memory})</li>
     * </ol>
     *
     * @param payload  the diff to review
     * @param cfg      the review configuration
     * @param prRef    a label identifying this review (PR URL or {@code "local"})
     * @param repoRoot the local repository root
     * @param log      consumer for progress log messages
     * @return the final ranked pipeline result
     * @throws Exception on LLM, database, or I/O errors
     */
    public static PipelineResult run(DiffPayload payload, Config cfg,
                                      String prRef, Path repoRoot,
                                      Consumer<String> log) throws Exception {
        // 1. Incremental filtering — requires memory to track review history
        DiffPayload reviewPayload = payload;
        if (cfg.incremental()) {
            reviewPayload = filterRecentlyReviewed(payload, repoRoot, log);
            if (reviewPayload.files().isEmpty()) {
                log.accept("All files were reviewed recently. Nothing new to review (--incremental).");
                return new PipelineResult(List.of(), 0, 0.0);
            }
        }

        // 2. Shared model (reused across pre-pipeline agents and consolidation)
        ChatLanguageModel model = ModelFactory.create(cfg);

        // 3. PR summarization
        log.accept("Summarizing changes...");
        String summaryCtx = buildSummaryContext(reviewPayload, model);

        // 4. Branch context (file snapshots, commit history, existing review comments)
        log.accept("Gathering branch context...");
        String branchCtx = BranchContextAgent.gather(repoRoot, reviewPayload, cfg);

        // 5. Pipeline (with or without memory)
        PipelineResult result;
        if (cfg.memory()) {
            try (var db = openDb(repoRoot)) {
                List<String> filePaths = reviewPayload.files().stream().map(FileDiff::filePath).toList();
                String memCtx = QueryAgent.query(db, filePaths);
                Set<String> knownKeys = db.getFindingsForFiles(filePaths).stream()
                    .map(r -> r.file() + ":" + r.line() + ":" + r.category())
                    .collect(Collectors.toSet());

                String combined = combine(cfg, summaryCtx, branchCtx, memCtx);
                result = Pipeline.run(reviewPayload, cfg, combined, knownKeys, log);

                IngestAgent.ingest(db, result.findings(), prRef);
                for (FileDiff f : reviewPayload.files())
                    if (f.filePath() != null) db.logFileReviewed(f.filePath());
                ConsolidationAgent.consolidate(db, cfg, model);
            }
        } else {
            result = Pipeline.run(reviewPayload, cfg, combine(cfg, summaryCtx, branchCtx, ""), Set.of(), log);
        }
        return result;
    }

    /**
     * Writes {@code result} using the specified output format.
     *
     * @param result the pipeline result to write
     * @param fmt    the format string: {@code "json"}, {@code "annotations"}, or anything
     *               else for Markdown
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

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static com.codereview.memory.MemoryDb openDb(Path repoRoot) throws Exception {
        return com.codereview.memory.MemoryDb.open(repoRoot.toString(), null);
    }

    private static DiffPayload filterRecentlyReviewed(DiffPayload payload, Path repoRoot,
                                                       Consumer<String> log) throws Exception {
        try (var db = openDb(repoRoot)) {
            List<FileDiff> unreviewed = new ArrayList<>();
            for (FileDiff f : payload.files()) {
                if (f.filePath() == null || !db.wasRecentlyReviewed(f.filePath(), 24))
                    unreviewed.add(f);
            }
            int skipped = payload.files().size() - unreviewed.size();
            if (skipped > 0)
                log.accept("Incremental: skipping %d recently reviewed file(s), reviewing %d."
                    .formatted(skipped, unreviewed.size()));
            return new DiffPayload(payload.source(), unreviewed, payload.prTitle(),
                payload.prDescription(), payload.baseRef(), payload.headRef(),
                payload.totalAdditions(), payload.totalDeletions(), payload.prUrl());
        }
    }

    private static String buildSummaryContext(DiffPayload payload, ChatLanguageModel model) {
        String summary = SummarizerAgent.summarize(payload, model);
        return summary.isBlank() ? ""
            : "## PR Summary\n" + summary + "\n\nUse this to understand the intent behind the changes.\n\n";
    }

    private static String combine(Config cfg, String summaryCtx, String branchCtx, String memCtx) {
        var sb = new StringBuilder();
        if (!cfg.profileContext().isBlank()) sb.append(cfg.profileContext()).append("\n\n");
        sb.append(summaryCtx);
        sb.append(branchCtx);
        sb.append(memCtx);
        return sb.toString();
    }
}
