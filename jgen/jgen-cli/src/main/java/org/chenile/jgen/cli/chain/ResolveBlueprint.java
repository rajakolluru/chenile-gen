package org.chenile.jgen.cli.chain;

import org.chenile.jgen.blueprints.Registry;
import org.chenile.jgen.cli.CliContext;
import org.chenile.owiz.Command;

/** Resolve the blueprint requested for sample emission. */
public class ResolveBlueprint implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        if (Registry.blueprints.isEmpty()) {
            System.err.println("No blueprints found!");
            context.stopped = true;
            return;
        }
        context.blueprint = context.resolver().resolve(context.options.generateBluePrint);
    }
}
