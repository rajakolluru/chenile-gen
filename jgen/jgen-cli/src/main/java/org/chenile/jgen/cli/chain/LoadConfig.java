package org.chenile.jgen.cli.chain;

import org.chenile.jgen.cli.CliContext;
import org.chenile.jgen.config.ConfigProvider;
import org.chenile.owiz.Command;

/** Load the selected configuration and expose its defaults to later stages. */
public class LoadConfig implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        context.config = context.configurations.obtainConfig(context.configFile);
        context.configMap = new ConfigProvider().getConfigAsMap(context.config);
    }
}
