package com.codereview.agent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregated output of a completed review pipeline run, including ranked findings and
 * execution statistics.
 */
public record PipelineResult(
    List<Finding> findings,
    int skippedCount,
    double durationSecs
) {
    /**
     * Counts findings grouped by {@link Severity}.
     *
     * @return a map from severity to the number of findings at that level;
     *         findings with a {@code null} severity are excluded
     */
    public Map<Severity, Integer> severityCounts() {
        Map<Severity, Integer> counts = new HashMap<>();
        for (Finding f : findings) {
            if (f.severity() != null) {
                counts.merge(f.severity(), 1, Integer::sum);
            }
        }
        return counts;
    }
}
