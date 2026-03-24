package com.codereview;

import com.codereview.cmd.RootCommand;
import picocli.CommandLine;

/**
 * Entry point for the agentic-code-reviewer CLI application.
 */
public class Main {
    /**
     * Launches the CLI, delegates to {@link com.codereview.cmd.RootCommand}, and exits with the
     * returned status code.
     *
     * @param args command-line arguments passed to picocli
     */
    public static void main(String[] args) {
        int exit = new CommandLine(new RootCommand()).execute(args);
        System.exit(exit);
    }
}
