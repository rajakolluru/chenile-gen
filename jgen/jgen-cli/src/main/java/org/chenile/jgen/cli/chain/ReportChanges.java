package org.chenile.jgen.cli.chain;

import java.nio.file.Path;
import org.chenile.jgen.cli.CliContext;
import org.chenile.jgen.provenance.Regenerator;
import org.chenile.owiz.Command;

/** Write the regeneration report and print the file classifications. */
public class ReportChanges implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        Regenerator.RegenerationReport report = context.regenerationReport;
        Path reportFile = Regenerator.writeReport(report);
        System.out.println("Regenerated " + report.previous().blueprint.name + " into " + report.regenerated());
        for (Regenerator.Change change : Regenerator.Change.values()) {
            var files = report.only(change);
            if (files.isEmpty()) continue;
            System.out.println(change + " (" + files.size() + ")");
            files.forEach(f -> System.out.println("  " + f.path()));
        }
        if (report.changes().isEmpty()) System.out.println("No differences: the project matches the current blueprint.");
        System.out.println("Report: " + reportFile);
        System.out.println("Compare with: git diff --no-index " + context.project + " " + report.regenerated());
    }
}
