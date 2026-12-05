package org.chenile.jgen.cli.chain;

import org.chenile.jgen.cli.CliContext;
import org.chenile.owiz.Command;

/** Print the generated blueprint and effective inputs. */
public class ReportGeneration implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        System.out.println("Blue print " + context.blueprint.name + " generated for inputs: ");
        System.out.println(context.inputs);
    }
}
