package org.chenile.jgen.cli.chain;

import org.chenile.jgen.cli.CliContext;
import org.chenile.owiz.Command;

/** Reject missing sample output options before any configuration is emitted. */
public class ValidateSampleOptions implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        if (context.options.outputFolder == null)
            throw new IllegalArgumentException("-g requires -o <folder> for the sample input");
    }
}
