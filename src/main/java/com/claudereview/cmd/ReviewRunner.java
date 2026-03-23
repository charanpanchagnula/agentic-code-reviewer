package com.claudereview.cmd;

import com.claudereview.agent.ModelFactory;
import com.claudereview.agent.Pipeline;
import com.claudereview.agent.PipelineResult;
import dev.langchain4j.model.chat.ChatLanguageModel;
import com.claudereview.config.Config;
import com.claudereview.diff.DiffPayload;
import com.claudereview.memory.ConsolidationAgent;
import com.claudereview.memory.IngestAgent;
import com.claudereview.memory.MemoryDb;
import com.claudereview.memory.QueryAgent;
import com.claudereview.output.AnnotationsOutput;
import com.claudereview.output.JsonOutput;
import com.claudereview.output.MarkdownOutput;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.function.Consumer;

public class ReviewRunner {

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

    public static void writeOutput(PipelineResult result, String fmt, String path) throws Exception {
        switch (fmt) {
            case "json"        -> JsonOutput.write(result, path);
            case "annotations" -> AnnotationsOutput.write(result, path);
            default            -> MarkdownOutput.write(result, path);
        }
    }
}
