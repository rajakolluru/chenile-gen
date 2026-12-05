package org.chenile.jgen.cli.chain;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.chenile.jgen.blueprints.BlueprintConfig;
import org.chenile.jgen.blueprints.Registry;
import org.chenile.jgen.cli.CliContext;
import org.chenile.jgen.remote.JgenSettings;
import org.chenile.owiz.Command;

/** List installed and cached blueprints in human or completion format. */
public class ListBlueprints implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        if (context.options.listBlueprints) listBlueprints(context);
        else listForPeople(context);
    }

    private void listBlueprints(CliContext context) throws IOException {
        for (var rows : blueprintsBySource(context).values())
            for (var row : rows) System.out.println(row[0] + "\t" + row[1]);
    }

    private void listForPeople(CliContext context) throws IOException {
        var sections = blueprintsBySource(context);
        int width = sections.values().stream().flatMap(List::stream).mapToInt(row -> row[0].length()).max().orElse(10);
        for (var section : sections.entrySet()) {
            if (section.getValue().isEmpty()) continue;
            System.out.println(section.getKey() + ":");
            for (var row : section.getValue()) System.out.printf("  %-" + width + "s  %s%n", row[0], row[1]);
            System.out.println();
        }
        System.out.println("Use one with: jgen -g <name> -o <folder>   (find more with: jgen --search [text])");
    }

    private Map<String, List<String[]>> blueprintsBySource(CliContext context) throws IOException {
        Map<String, List<String[]>> sections = new LinkedHashMap<>();
        List<String[]> installed = new ArrayList<>();
        Registry.blueprints.values().stream()
                .sorted(Comparator.comparing((BlueprintConfig b) -> b.name))
                .forEach(b -> installed.add(new String[]{b.name, oneLine(b.description)}));
        sections.put("Installed blueprints", installed);
        List<String[]> fromCatalogs = new ArrayList<>();
        try {
            for (var catalog : context.resolver().catalogs().cachedOnly())
                for (var entry : catalog.catalog().blueprints.entrySet())
                    fromCatalogs.add(new String[]{entry.getKey(), oneLine(entry.getValue().description)
                            + " (catalog " + catalog.alias() + ")"});
        } catch (IOException ignored) {
            // listing must never fail
        }
        sections.put("From cached catalogs", fromCatalogs);
        List<String[]> cachedReleases = new ArrayList<>();
        sections.put("Cached GitHub releases", cachedReleases);
        Path cache = JgenSettings.home().resolve("cache").resolve("github");
        if (!Files.isDirectory(cache)) return sections;
        try (var versions = Files.find(cache, 3, (p, a) -> a.isDirectory() && cache.relativize(p).getNameCount() == 3)) {
            versions.map(cache::relativize).sorted()
                    .forEach(p -> cachedReleases.add(new String[]{"github:" + p.getName(0) + "/" + p.getName(1)
                            + "@" + p.getName(2), "cached release"}));
        }
        return sections;
    }

    private String oneLine(String text) {
        return text == null ? "" : text.replaceAll("\\s+", " ").trim();
    }
}
