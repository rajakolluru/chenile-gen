package org.chenile.jgen.cli.chain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.chenile.jgen.blueprints.BlueprintConfig;
import org.chenile.jgen.blueprints.Registry;
import org.chenile.jgen.cli.CliContext;
import org.chenile.owiz.Command;

/** Search installed blueprints and catalogs, reporting unavailable catalogs. */
public class SearchBlueprints implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        String needle = context.options.searchText.toLowerCase(Locale.ROOT).trim();
        List<String[]> rows = new ArrayList<>();
        Registry.blueprints.values().stream()
                .filter(b -> needle.isEmpty() || (b.name + " " + Objects.toString(b.description, "") + " "
                        + Objects.toString(b.category, "")).toLowerCase(Locale.ROOT).contains(needle))
                .sorted(Comparator.comparing((BlueprintConfig b) -> b.name))
                .forEach(b -> rows.add(new String[]{"installed/" + b.name, oneLine(b.description),
                        b.category == null || b.category.isBlank() ? "" : "[" + b.category + "]"}));
        var catalogs = context.resolver().catalogs();
        var loaded = catalogs.all();
        for (var match : catalogs.search(context.options.searchText))
            rows.add(new String[]{match.catalog().alias() + "/" + match.name(), oneLine(match.entry().description),
                    match.entry().source + (match.entry().tags.isEmpty() ? "" : "  [" + String.join(", ", match.entry().tags) + "]")});
        List<String> searched = new ArrayList<>(List.of("installed"));
        loaded.forEach(catalog -> searched.add(catalog.alias()));

        if (rows.isEmpty()) {
            System.out.println(needle.isEmpty() ? "No blueprints are installed, and no catalog lists any."
                    : "No installed blueprint or catalog entry matches \"" + context.options.searchText.trim() + "\" (searched: "
                    + String.join(", ", searched) + ").");
        } else {
            int width = rows.stream().mapToInt(row -> row[0].length()).max().orElse(10);
            for (var row : rows) {
                System.out.printf("%-" + width + "s  %s%n", row[0], row[1]);
                if (!row[2].isEmpty()) System.out.printf("%-" + width + "s  %s%n", "", row[2]);
            }
        }
        System.out.println();
        if (loaded.isEmpty())
            System.out.println("No catalog could be read" + (context.options.offline ? " (offline, and none is cached)" : "")
                    + "; only installed blueprints were searched.");
        else if (loaded.stream().allMatch(catalog -> catalog.catalog().blueprints.isEmpty()))
            System.out.println("The catalogs " + searched.subList(1, searched.size()) + " list no blueprints yet.");
        if (!rows.isEmpty())
            System.out.println("Use one with: jgen -g <name> -o <folder>   (catalog entries also as <catalog>/<name> or <name>@<version>)");
    }

    private String oneLine(String text) {
        return text == null ? "" : text.replaceAll("\\s+", " ").trim();
    }
}
