package org.chenile.jgen.cli.chain;

import org.chenile.jgen.blueprints.BlueprintExecutor;
import org.chenile.jgen.cli.CliContext;
import org.chenile.owiz.Command;

/** Delegate rendering, hooks and provenance to the existing blueprint OWIZ flow. */
public class ExecuteBlueprint implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        new BlueprintExecutor().execute(context.blueprint, context.config, context.inputs);
    }
}
