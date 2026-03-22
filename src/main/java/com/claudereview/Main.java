package com.claudereview;

import com.claudereview.cmd.RootCommand;
import picocli.CommandLine;

public class Main {
    public static void main(String[] args) {
        int exit = new CommandLine(new RootCommand()).execute(args);
        System.exit(exit);
    }
}
