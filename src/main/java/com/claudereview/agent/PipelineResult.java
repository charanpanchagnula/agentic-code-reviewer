package com.claudereview.agent;

import java.util.List;
import java.util.Map;
import java.util.HashMap;

public record PipelineResult(
    List<Finding> findings,
    AggregatedUsage usage,
    int skippedCount,
    double durationSecs
) {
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
