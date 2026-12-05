package org.chenile.jgen.cli;

import java.io.Console;
import java.io.File;
import java.nio.file.Path;
import java.util.Map;
import java.util.Scanner;
import org.chenile.jgen.blueprints.BlueprintConfig;
import org.chenile.jgen.config.Config;
import org.chenile.jgen.provenance.Regenerator;
import org.chenile.jgen.remote.BlueprintResolver;
import org.chenile.jgen.remote.TrustPrompt;

/** State belonging to one CLI invocation; commands hold no invocation state. */
public class CliContext {
    public final CliOptions options;
    public final CliConfigurations configurations = new CliConfigurations();
    public File configFile;
    public Config config;
    public Map<String, Object> configMap;
    public BlueprintConfig blueprint;
    public Map<String, Object> suppliedInputs;
    public Map<String, Object> inputs;
    public Path project;
    public Regenerator.RegenerationReport regenerationReport;
    public boolean stopped;
    private BlueprintResolver resolver;
    private Scanner scanner;

    public CliContext(CliOptions options) {
        this.options = options;
        this.configFile = options.configFile;
    }

    /** Open only for prompting. The process owns System.in, so commands never close it. */
    public Scanner scanner() {
        if (scanner == null) scanner = new Scanner(System.in);
        return scanner;
    }

    public BlueprintResolver resolver() {
        if (resolver == null) resolver = BlueprintResolver.defaults(consolePrompt(), options.offline, options.trustAll);
        return resolver;
    }

    private TrustPrompt consolePrompt() {
        return reference -> {
            Console console = System.console();
            if (console == null) return TrustPrompt.Decision.DENY;
            String answer = console.readLine("%ngithub:%s is not a trusted blueprint source. Blueprints run Java code on "
                    + "your machine.%nTrust it? [y] this time, [a]lways, [N]o: ", reference.repository());
            if (answer == null) return TrustPrompt.Decision.DENY;
            return switch (answer.trim().toLowerCase()) {
                case "y", "yes" -> TrustPrompt.Decision.ALLOW_ONCE;
                case "a", "always" -> TrustPrompt.Decision.ALLOW_ALWAYS;
                default -> TrustPrompt.Decision.DENY;
            };
        };
    }
}
