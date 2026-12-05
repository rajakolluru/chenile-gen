package org.chenile.jgen.cli.chain;

import org.chenile.jgen.blueprints.BlueprintConfig;
import org.chenile.jgen.cli.CliContext;
import org.chenile.owiz.Command;

/** Print the resolved blueprint identity, source and usage. */
public class DescribeBlueprint implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        BlueprintConfig blueprint = context.blueprint;
        System.out.println("Blueprint   " + blueprint.name + (blueprint.version == null ? "" : " " + blueprint.version));
        if (blueprint.description != null) System.out.println("            " + blueprint.description);
        if (blueprint.fetchedFrom != null) System.out.println("Source      " + blueprint.fetchedFrom);
        if (blueprint.sha256 != null) System.out.println("SHA-256     " + blueprint.sha256);
        System.out.println("Use it with: jgen -g " + (blueprint.fetchedFrom != null ? blueprint.fetchedFrom : blueprint.name)
                + " -o <folder>");
    }
}
