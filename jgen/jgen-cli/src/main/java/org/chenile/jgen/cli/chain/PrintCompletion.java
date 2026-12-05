package org.chenile.jgen.cli.chain;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.chenile.jgen.cli.CliContext;
import org.chenile.owiz.Command;

/** Print the requested shell completion resource. */
public class PrintCompletion implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        String resource = switch (context.options.completionShell.toLowerCase()) {
            case "bash" -> "completion/jgen.bash";
            case "zsh" -> "completion/_jgen";
            case "fish" -> "completion/jgen.fish";
            default -> throw new IllegalArgumentException("--completion supports bash, zsh and fish, not " + context.options.completionShell);
        };
        try (var in = PrintCompletion.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) throw new IOException("Missing " + resource + " in the jgen jar");
            System.out.print(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }
}
