package com.claudereview.cmd;

import picocli.CommandLine.Command;

@Command(
    name = "claude-review",
    mixinStandardHelpOptions = true,
    version = "1.0.0",
    description = "Multi-agent AI code review CLI",
    subcommands = {
        DiffCommand.class,
        PrCommand.class,
        MemoryCommand.class,
        InsightsCommand.class
    }
)
public class RootCommand implements Runnable {
    @Override
    public void run() {
        new picocli.CommandLine(this).usage(System.out);
    }
}
