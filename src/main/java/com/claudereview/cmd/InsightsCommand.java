package com.claudereview.cmd;

import com.claudereview.memory.MemoryDb;
import picocli.CommandLine.Command;
import java.util.List;
import java.util.concurrent.Callable;

@Command(name = "insights", description = "Show cross-PR pattern insights")
public class InsightsCommand implements Callable<Integer> {
    @Override
    public Integer call() throws Exception {
        try (MemoryDb db = MemoryDb.open(System.getProperty("user.dir"), null)) {
            List<String> insights = db.getRecentConsolidations(20);
            if (insights.isEmpty()) {
                System.out.println("No insights yet. Run more reviews with --memory to build history.");
            } else {
                System.out.println("## Cross-PR Insights\n");
                insights.forEach(i -> System.out.println("- " + i));
            }
        }
        return 0;
    }
}
