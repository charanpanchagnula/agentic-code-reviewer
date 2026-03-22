package com.claudereview.cmd;

import picocli.CommandLine.Command;

@Command(name = "diff", description = "Review staged or range diff")
public class DiffCommand implements Runnable {
    @Override
    public void run() {
        System.out.println("TODO: diff");
    }
}
