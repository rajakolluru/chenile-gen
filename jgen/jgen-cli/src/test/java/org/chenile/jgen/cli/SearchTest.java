package org.chenile.jgen.cli;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** --search covers installed blueprints as well as catalogs, and explains empty or unreadable catalogs. */
class SearchTest {
    @TempDir Path temporary;
    private String previousHome;

    @BeforeEach void useATemporaryJgenHome() {
        previousHome = System.getProperty("jgen.home.dir");
        System.setProperty("jgen.home.dir", temporary.toString());
    }

    @AfterEach void restoreTheJgenHome() {
        if (previousHome == null) System.clearProperty("jgen.home.dir");
        else System.setProperty("jgen.home.dir", previousHome);
    }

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

    private void cacheOfficialCatalog(String blueprints) throws Exception {
        Path cached = temporary.resolve("cache/catalogs/ajapros/jgen-catalog/catalog.json");
        Files.createDirectories(cached.getParent());
        Files.writeString(cached, "{\"schema\":\"jgen.catalog/1\",\"blueprints\":{" + blueprints + "}}");
    }

    @Test void blankTextListsInstalledBlueprintsAndSaysNoCatalogWasRead() {
        String output = run("--search", "", "--offline");
        assertTrue(output.lines().anyMatch(line -> line.startsWith("installed/chenile-service ")), output);
        assertTrue(output.contains("No catalog could be read (offline, and none is cached)"), output);
        assertTrue(output.contains("jgen -g <name> -o <folder>"), output);
        assertEquals(output, run("--search", "--offline"));
    }

    @Test void textNarrowsInstalledBlueprintsIgnoringCase() {
        String output = run("--search", "MINIMONOLITH", "--offline");
        assertTrue(output.contains("installed/minimonolith"), output);
        assertFalse(output.contains("installed/chenile-service "), output);
    }

    @Test void noMatchNamesWhatWasSearched() throws Exception {
        cacheOfficialCatalog("");
        String output = run("--search", "zz-no-such-blueprint", "--offline");
        assertTrue(output.contains("No installed blueprint or catalog entry matches \"zz-no-such-blueprint\" "
                + "(searched: installed, ajapros)."), output);
        assertFalse(output.contains("Use one with"), output);
    }

    @Test void anEmptyCatalogIsCalledOut() throws Exception {
        cacheOfficialCatalog("");
        String output = run("--search", "", "--offline");
        assertTrue(output.contains("The catalogs [ajapros] list no blueprints yet."), output);
    }

    @Test void catalogEntriesFollowInstalledOnes() throws Exception {
        cacheOfficialCatalog("\"terraform\":{\"source\":\"github:acme/jgen-terraform\",\"description\":\"Terraform modules\",\"tags\":[\"iac\"]}");
        String output = run("--search", "", "--offline");
        int installed = output.indexOf("installed/chenile-service");
        int catalog = output.indexOf("ajapros/terraform");
        assertTrue(installed >= 0 && catalog > installed, output);
        assertTrue(output.contains("github:acme/jgen-terraform  [iac]"), output);
        assertTrue(run("--search", "IAC", "--offline").contains("ajapros/terraform"));
        assertFalse(output.contains("list no blueprints yet"), output);
    }
}
