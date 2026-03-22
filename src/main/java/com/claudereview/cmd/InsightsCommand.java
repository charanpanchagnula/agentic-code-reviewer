package com.claudereview.cmd;

import picocli.CommandLine.Command;

@Command(name = "insights", description = "Show cross-PR pattern insights")
public class InsightsCommand implements Runnable {
    @Override
    public void run() {
        System.out.println("TODO: insights");
    }
}
