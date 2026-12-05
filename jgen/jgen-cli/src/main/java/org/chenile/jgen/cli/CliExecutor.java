package org.chenile.jgen.cli;

import org.chenile.jgen.util.ProcessorFactory;
import org.chenile.owiz.config.impl.XmlOrchConfigurator;
import org.chenile.owiz.impl.OrchExecutorImpl;

/** Executes the CLI flow using the same OWIZ wiring as BlueprintExecutor. */
public class CliExecutor {
    private final OrchExecutorImpl<CliContext> executor;

    public CliExecutor() {
        XmlOrchConfigurator<CliContext> configurator = new XmlOrchConfigurator<>();
        configurator.setBeanFactoryAdapter(new ProcessorFactory("org.chenile.jgen.cli.chain."));
        configurator.setFilename("org/chenile/jgen/cli/cli-processors.xml");
        executor = new OrchExecutorImpl<>();
        executor.setOrchConfigurator(configurator);
    }

    public void execute(CliContext context) throws Exception {
        executor.execute(context);
    }
}
