package org.chenile.jgen.cli;

import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class ListBlueprintsTest {

    private String run(String... args) {
        PrintStream original = System.out;
        var captured = new ByteArrayOutputStream();
        System.setOut(new PrintStream(captured, true, StandardCharsets.UTF_8));
        try {
            assertEquals(0, new CommandLine(new GenMain()).execute(args));
        } finally {
            System.setOut(original);
        }
        return captured.toString(StandardCharsets.UTF_8);
    }

    @Test void listShowsInstalledBlueprintsInAlignedColumnsUnderAHeading() {
        String output = run("--list");
        assertTrue(output.startsWith("Installed blueprints:\n"), output);
        assertTrue(output.lines().anyMatch(line -> line.matches("  chenile-service +\\S.*")), output);
        assertFalse(output.contains("\t"), "the human listing has no tabs");
        assertTrue(output.contains("jgen -g <name>"), output);
        assertEquals(output, run("-l"));
    }

    @Test void hiddenCompletionListingKeepsItsTabSeparatedFormat() {
        String output = run("--list-blueprints");
        assertTrue(output.lines().anyMatch(line -> line.startsWith("chenile-service\t")), output);
        assertTrue(output.lines().allMatch(line -> line.contains("\t")), output);
    }

    @Test void listIsNotHiddenFromHelpButTheCompletionListingIs() {
        var usage = new CommandLine(new GenMain()).getUsageMessage();
        assertTrue(usage.contains("--list "), usage);
        assertFalse(usage.contains("--list-blueprints"), usage);
    }
}
