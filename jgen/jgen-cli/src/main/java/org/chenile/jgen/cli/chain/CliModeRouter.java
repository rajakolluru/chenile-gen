package org.chenile.jgen.cli.chain;

import org.chenile.jgen.cli.CliContext;
import org.chenile.jgen.cli.CliOptions;
import org.chenile.owiz.impl.Router;

/** Preserve the CLI's first-matching-option precedence, with generation as the default. */
public class CliModeRouter extends Router<CliContext> {
    @Override
    protected String computeRoutingString(CliContext context) {
        CliOptions options = context.options;
        if (options.completionShell != null) return "completion";
        if (options.searchText != null) return "search";
        if (options.listExtensions) return "extensions";
        if (options.listBlueprints || options.listForPeople) return "listing";
        if (options.fetchBlueprint != null) return "fetch";
        if (options.regenerateProject != null) return "regenerate";
        if (options.generateBluePrint != null) return "sample";
        if (options.configFileToEmit != null) return "config";
        return "generate";
    }
}
