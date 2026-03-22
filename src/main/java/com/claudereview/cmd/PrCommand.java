package com.claudereview.cmd;

import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;

@Command(name = "pr", description = "Review a pull request")
public class PrCommand implements Runnable {
    @Parameters(index = "0", description = "PR URL or number")
    String prRef;

    @Override
    public void run() {
        System.out.println("TODO: pr " + prRef);
    }
}
