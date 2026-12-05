package org.chenile.jgen.cli;

import picocli.CommandLine;

/** Picocli entry point; CLI orchestration is defined in cli-processors.xml. */
@CommandLine.Command(name = "jgen", mixinStandardHelpOptions = true,
        versionProvider = VersionProvider.class,
        description = "Java Based Blueprint Generator with support for plugins")
public class GenMain implements Runnable {
    @CommandLine.Mixin
    private CliOptions options = new CliOptions();

    public static void main(String... args) {
        System.exit(new CommandLine(new GenMain()).execute(args));
    }

    @Override
    public void run() {
        try {
            new CliExecutor().execute(new CliContext(options));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
