package com.claudereview.agent;
import com.claudereview.config.Config;
import com.claudereview.diff.DiffPayload;
import com.claudereview.diff.FileDiff;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

public class Pipeline {
    private static final Map<String, double[]> PRICES = Map.of(
        "claude-haiku-4-5-20251001", new double[]{0.80, 4.00},
        "claude-sonnet-4-6",         new double[]{3.00, 15.00},
        "claude-opus-4-6",           new double[]{15.00, 75.00}
    );

    public static double computeCost(int inputTokens, int outputTokens, String model) {
        double[] p = PRICES.getOrDefault(model, new double[]{3.00, 15.00});
        return (inputTokens / 1_000_000.0) * p[0] + (outputTokens / 1_000_000.0) * p[1];
    }

    public static PipelineResult run(DiffPayload payload, Config cfg,
                                      String memoryContext, Consumer<String> log) throws Exception {
        long start = System.currentTimeMillis();
        List<FocusArea> areas = cfg.focus();
        log.accept("Running %d finder agents...".formatted(areas.size()));

        List<List<FileDiff>> splits = splitForAgents(payload.files(), areas.size());
        List<Finding> allFindings = Collections.synchronizedList(new ArrayList<>());
        List<TokenUsage> usages = Collections.synchronizedList(new ArrayList<>());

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
                        List<Finding> found = FinderAgent.run(focus, diffText, memoryContext, cfg);
                        allFindings.addAll(found);
                        log.accept("  Finder %d (%s): %d findings".formatted(idx + 1, focus, found.size()));
                    } catch (Exception e) {
                        log.accept("  Finder %d (%s) failed: %s".formatted(idx + 1, focus, e.getMessage()));
                    } finally { sem.release(); }
                    return null;
                }));
            }
            for (Future<?> f : futures) { try { f.get(); } catch (Exception e) { log.accept("Agent error: " + e.getMessage()); } }
        }

        if (allFindings.isEmpty()) {
            log.accept("No findings.");
            return new PipelineResult(List.of(), aggregate(usages, cfg.model()), 0,
                (System.currentTimeMillis() - start) / 1000.0);
        }

        String fullDiff = payload.files().stream()
            .map(f -> f.rawDiff() != null ? f.rawDiff() : "")
            .reduce("", String::concat);
        List<Finding> accepted = VerifierAgent.verify(new ArrayList<>(allFindings), fullDiff, cfg);
        List<Finding> ranked = RankerAgent.rank(accepted, fullDiff, cfg);

        double secs = (System.currentTimeMillis() - start) / 1000.0;
        AggregatedUsage usage = aggregate(usages, cfg.model());
        log.accept("Done. Cost: $%.4f | Time: %.1fs".formatted(usage.estimatedCostUsd(), secs));
        return new PipelineResult(ranked, usage, allFindings.size() - accepted.size(), secs);
    }

    private static AggregatedUsage aggregate(List<TokenUsage> usages, String model) {
        int in = 0, out = 0;
        for (TokenUsage u : usages) { in += u.inputTokens(); out += u.outputTokens(); }
        return new AggregatedUsage(new ArrayList<>(usages), in, out, computeCost(in, out, model));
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
