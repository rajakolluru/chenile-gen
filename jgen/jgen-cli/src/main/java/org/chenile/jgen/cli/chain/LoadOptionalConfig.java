package org.chenile.jgen.cli.chain;

import org.chenile.jgen.cli.CliContext;
import org.chenile.owiz.Command;

/** Load an explicit regeneration override; otherwise retain the recorded configuration. */
public class LoadOptionalConfig implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        if (context.configFile != null)
            context.config = context.configurations.obtainConfig(context.configFile);
    }
}
