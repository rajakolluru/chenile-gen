package org.chenile.jgen.cli.chain;

import java.util.TreeSet;
import org.chenile.jgen.cli.CliContext;
import org.chenile.jgen.ext.Extensions;
import org.chenile.owiz.Command;

/** Describe installed template engines, language packs, path tags and helpers. */
public class ListExtensions implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        var all = Extensions.all();
        System.out.println("Template engines:");
        for (var engine : Extensions.engines())
            System.out.println("  " + describe(all.get(engine.name())) + "  *" + engine.extension());
        System.out.println("Language packs:");
        for (var pack : Extensions.packs()) {
            System.out.println("  " + describe(all.get(pack.name())));
            for (var rule : pack.rules()) System.out.println("      " + rule.name() + "  " + rule.description());
            for (var helper : new TreeSet<>(pack.helpers().keySet())) System.out.println("      helper " + helper);
        }
        System.out.println("Path tags (in the order they run):");
        for (var tag : Extensions.tags())
            System.out.println("  " + describe(all.get(tag.name())) + "  order " + tag.order());
        System.out.println("Template helpers: " + String.join(", ",
                new TreeSet<>(Extensions.helpers().keySet())));
    }

    private String describe(Extensions.Entry entry) {
        String version = entry.version();
        return entry.name() + (version == null ? "" : " " + version) + (entry.builtIn() ? " (built in)"
                : " (" + entry.implementation().getClass().getName() + ")");
    }
}
