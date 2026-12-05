package org.chenile.jgen.cli.chain;

import org.chenile.jgen.blueprints.BlueprintPayloadValidator;
import org.chenile.jgen.blueprints.PayloadIssue;
import org.chenile.jgen.blueprints.PayloadValidation;
import org.chenile.jgen.cli.CliContext;
import org.chenile.owiz.Command;

/** Report all supplied-input problems before generation writes any files. */
public class ValidateSuppliedInputs implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        if (context.suppliedInputs == null) return;
        PayloadValidation validation = BlueprintPayloadValidator.validate(context.blueprint, context.config, context.suppliedInputs);
        for (PayloadIssue warning : validation.warnings())
            System.err.println("Warning: " + warning);
        if (validation.valid()) return;
        StringBuilder message = new StringBuilder("Input file " + context.options.inputFile + " has "
                + validation.errors().size() + " error(s) for blueprint " + context.blueprint.name + ":");
        for (PayloadIssue error : validation.errors())
            message.append(System.lineSeparator()).append("  - ").append(error);
        throw new IllegalArgumentException(message.toString());
    }
}
