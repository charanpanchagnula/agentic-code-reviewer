package com.codereview.agent;

import com.codereview.config.Config;
import com.codereview.diff.DiffPayload;
import com.codereview.diff.FileDiff;
import dev.langchain4j.model.chat.ChatLanguageModel;
import java.util.*;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Orchestrates the multi-agent review pipeline: parallel finder agents → verifier → ranker.
 *
 * <p>Each {@link FocusArea} is handled by a dedicated {@link FinderAgent} running on a
 * virtual thread. Results are then verified and ranked before being returned.
 */
public class Pipeline {
    private static final Map<String, double[]> PRICES = Map.of(
        "claude-haiku-4-5-20251001", new double[]{0.80,  4.00},
        "claude-sonnet-4-6",         new double[]{3.00,  15.00},
        "claude-opus-4-6",           new double[]{15.00, 75.00},
        "gpt-4o",                    new double[]{2.50,  10.00},
        "gpt-4o-mini",               new double[]{0.15,   0.60},
        "gemini-1.5-pro",            new double[]{1.25,   5.00},
        "gemini-1.5-flash",          new double[]{0.075,  0.30}
    );

    /**
     * Estimates the USD cost for a given token usage and model.
     *
     * <p>Uses built-in per-million-token pricing; defaults to Sonnet rates for unknown models.
     *
     * @param inputTokens  number of prompt tokens consumed
     * @param outputTokens number of completion tokens generated
     * @param model        the model identifier (e.g. {@code "claude-haiku-4-5-20251001"})
     * @return estimated cost in USD
     */
    public static double computeCost(int inputTokens, int outputTokens, String model) {
        double[] p = PRICES.getOrDefault(model, new double[]{3.00, 15.00});
        return (inputTokens / 1_000_000.0) * p[0] + (outputTokens / 1_000_000.0) * p[1];
    }

    /**
     * Runs the full review pipeline against the given diff.
     *
     * @param payload       the parsed diff to review
     * @param cfg           review configuration (agents, model, concurrency, etc.)
     * @param memoryContext optional memory context string prepended to finder prompts
     * @param knownKeys     set of {@code "file:line:category"} keys to suppress
     * @param log           consumer that receives progress log messages
     * @return the final ranked {@link PipelineResult}
     * @throws Exception if all finder agents fail, or if verifier/ranker encounter errors
     */
    public static PipelineResult run(DiffPayload payload, Config cfg,
                                      String memoryContext, Set<String> knownKeys,
                                      Consumer<String> log) throws Exception {
        long start = System.currentTimeMillis();
        ChatLanguageModel model = ModelFactory.create(cfg);
        List<FocusArea> areas = cfg.focus();
        log.accept("Running %d finder agents...".formatted(areas.size()));

        List<List<FileDiff>> splits = splitForAgents(payload.files(), areas.size());
        List<Finding> allFindings = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger failureCount = new AtomicInteger(0);

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Semaphore sem = new Semaphore(cfg.concurrentAgents());
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < areas.size(); i++) {
                final int idx = i;
                final FocusArea focus = areas.get(i);
                final String diffText = serializeFiles(idx < splits.size() ? splits.get(idx) : payload.files());
                futures.add(executor.submit(() -> {
                    sem.acquireUninterruptibly();
                    try {
                        List<Finding> found = FinderAgent.run(focus, diffText, memoryContext, knownKeys, cfg, model);
                        allFindings.addAll(found);
                        log.accept("  Finder %d (%s): %d findings".formatted(idx + 1, focus, found.size()));
                    } catch (Exception e) {
                        failureCount.incrementAndGet();
                        log.accept("  Finder %d (%s) failed: %s".formatted(idx + 1, focus, e.getMessage()));
                    } finally { sem.release(); }
                    return null;
                }));
            }
            for (Future<?> f : futures) { try { f.get(); } catch (Exception e) { log.accept("Agent error: " + e.getMessage()); } }
        }

        if (failureCount.get() == areas.size()) {
            throw new RuntimeException("All %d finder agents failed — check API key and model config".formatted(areas.size()));
        }

        if (allFindings.isEmpty()) {
            log.accept("No findings.");
            return new PipelineResult(List.of(), 0, (System.currentTimeMillis() - start) / 1000.0);
        }

        String fullDiff = payload.files().stream()
                .map(f -> f.rawDiff() != null ? f.rawDiff() : "")
                .reduce("", String::concat);
        List<Finding> accepted = VerifierAgent.verify(new ArrayList<>(allFindings), fullDiff, cfg, model);
        List<Finding> ranked = RankerAgent.rank(accepted, fullDiff, cfg, model);

        double secs = (System.currentTimeMillis() - start) / 1000.0;
        log.accept("Done. Time: %.1fs".formatted(secs));
        return new PipelineResult(ranked, allFindings.size() - accepted.size(), secs);
    }

    private static List<List<FileDiff>> splitForAgents(List<FileDiff> files, int n) {
        List<List<FileDiff>> result = new ArrayList<>();
        for (int i = 0; i < n; i++) result.add(new ArrayList<>());
        for (int i = 0; i < files.size(); i++) result.get(i % n).add(files.get(i));
        return result;
    }

    private static String serializeFiles(List<FileDiff> files) {
        StringBuilder sb = new StringBuilder();
        for (FileDiff f : files) if (f.rawDiff() != null) sb.append(f.rawDiff()).append("\n");
        return sb.toString();
    }
}
