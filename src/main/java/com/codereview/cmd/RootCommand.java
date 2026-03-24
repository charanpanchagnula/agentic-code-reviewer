package com.codereview.cmd;

import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Spec;

@Command(
    name = "agentic-code-reviewer",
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
/**
 * Root picocli command for the {@code agentic-code-reviewer} CLI.
 *
 * <p>Prints usage when invoked without a subcommand.
 */
public class RootCommand implements Runnable {
    @Spec CommandSpec spec;

    /**
     * Prints the usage help to stdout when no subcommand is provided.
     */
    @Override
    public void run() {
        spec.commandLine().usage(System.out);
    }
}
