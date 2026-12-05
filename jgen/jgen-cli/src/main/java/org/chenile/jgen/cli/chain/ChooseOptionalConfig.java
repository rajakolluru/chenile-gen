package org.chenile.jgen.cli.chain;

import org.chenile.jgen.cli.CliContext;
import org.chenile.owiz.Command;

/** Offer named configurations only for interactive generation without an explicit selection. */
public class ChooseOptionalConfig implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        if (context.options.inputFile == null && context.configFile == null)
            context.configurations.chooseConfig(context);
    }
}
