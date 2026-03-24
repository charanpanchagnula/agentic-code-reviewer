package com.codereview.cmd;

import com.codereview.memory.MemoryDb;
import picocli.CommandLine;
import picocli.CommandLine.*;
import java.nio.file.*;
import java.util.concurrent.Callable;

@Command(name = "memory", description = "Manage the memory layer",
    subcommands = {MemoryCommand.Status.class, MemoryCommand.Clear.class})
/**
 * Subcommand group for managing the persistent memory database.
 *
 * <p>Available sub-subcommands: {@code status} and {@code clear}.
 */
public class MemoryCommand implements Runnable {
    @Spec CommandLine.Model.CommandSpec spec;

    /**
     * Prints usage help when invoked without a sub-subcommand.
     */
    @Override
    public void run() {
        spec.commandLine().usage(System.out);
    }

    @Command(name = "status", description = "Show memory database stats")
    static class Status implements Callable<Integer> {
        @Override
        public Integer call() throws Exception {
            String root = System.getProperty("user.dir");
            try (MemoryDb db = MemoryDb.open(root, null)) {
                var findings = db.getFindingsForFiles(null);
                System.out.println("Findings: " + findings.size());
                System.out.println("DB: " + root + "/.agentic-code-reviewer/memory.db");
            }
            return 0;
        }
    }

    @Command(name = "clear", description = "Delete the memory database")
    static class Clear implements Callable<Integer> {
        @Override
        public Integer call() throws Exception {
            var p = Path.of(System.getProperty("user.dir"), ".agentic-code-reviewer", "memory.db");
            Files.deleteIfExists(p);
            System.out.println("Memory cleared.");
            return 0;
        }
    }
}
