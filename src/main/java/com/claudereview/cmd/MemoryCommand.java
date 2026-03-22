package com.claudereview.cmd;

import picocli.CommandLine.Command;

@Command(name = "memory", description = "Manage the memory layer",
         subcommands = {
             MemoryCommand.StartCommand.class,
             MemoryCommand.StopCommand.class,
             MemoryCommand.StatusCommand.class,
             MemoryCommand.ClearCommand.class
         })
public class MemoryCommand implements Runnable {
    @Override
    public void run() {
        System.out.println("TODO: memory");
    }

    @Command(name = "start") public static class StartCommand implements Runnable { public void run() { System.out.println("TODO: memory start"); } }
    @Command(name = "stop")  public static class StopCommand  implements Runnable { public void run() { System.out.println("TODO: memory stop");  } }
    @Command(name = "status") public static class StatusCommand implements Runnable { public void run() { System.out.println("TODO: memory status"); } }
    @Command(name = "clear") public static class ClearCommand implements Runnable { public void run() { System.out.println("TODO: memory clear"); } }
}
