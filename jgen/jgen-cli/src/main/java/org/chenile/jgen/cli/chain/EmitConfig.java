package org.chenile.jgen.cli.chain;

import java.nio.file.Path;
import org.chenile.jgen.cli.CliContext;
import org.chenile.owiz.Command;

/** Emit a bundled configuration and select it unless an explicit configuration was supplied. */
public class EmitConfig implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        if (context.options.configFileToEmit == null) return;
        Path emitted = context.configurations.emitConfigFile(context.options.configFileToEmit);
        if (context.configFile == null) context.configFile = emitted.toFile();
    }
}
