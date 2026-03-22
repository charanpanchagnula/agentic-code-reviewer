package com.claudereview.cmd;

import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Spec;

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
    @Spec CommandSpec spec;

    @Override
    public void run() {
        spec.commandLine().usage(System.out);
    }
}
