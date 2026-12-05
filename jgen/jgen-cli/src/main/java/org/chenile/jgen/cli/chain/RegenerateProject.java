package org.chenile.jgen.cli.chain;

import java.nio.file.Path;
import org.chenile.jgen.cli.CliContext;
import org.chenile.jgen.provenance.Regenerator;
import org.chenile.owiz.Command;

/** Generate a separate project using the recorded inputs and requested overrides. */
public class RegenerateProject implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        context.project = context.options.regenerateProject.toPath().toAbsolutePath().normalize();
        Path into = context.options.regenerateInto != null ? context.options.regenerateInto.toPath()
                : context.project.resolveSibling(context.project.getFileName() + ".regenerated");
        context.regenerationReport = new Regenerator().regenerate(context.project, into, context.config,
                context.resolver(), context.options.regenerateWith);
    }
}
