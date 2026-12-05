package org.chenile.jgen.cli.chain;

import org.chenile.jgen.cli.CliContext;
import org.chenile.owiz.Command;

/** Resolve and cache the requested blueprint using the invocation trust policy. */
public class FetchBlueprint implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        context.blueprint = context.resolver().resolve(context.options.fetchBlueprint);
    }
}
