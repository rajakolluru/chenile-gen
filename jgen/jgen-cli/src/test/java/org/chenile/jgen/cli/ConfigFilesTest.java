package org.chenile.jgen.cli;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Named configurations live in ~/.jgen/configs; -c and -e take a name or an absolute path. */
class ConfigFilesTest {
    @TempDir Path temporary;
    private final ObjectMapper json = new ObjectMapper();
    private Path configs;
    private String previousHome;
    private String output;

    @BeforeEach void useATemporaryJgenHome() {
        previousHome = System.getProperty("jgen.home.dir");
        System.setProperty("jgen.home.dir", temporary.resolve("home").toString());
        configs = temporary.resolve("home/configs");
    }

    @AfterEach void restoreTheJgenHome() {
        if (previousHome == null) System.clearProperty("jgen.home.dir");
        else System.setProperty("jgen.home.dir", previousHome);
    }

    private int execute(String... args) {
        PrintStream original = System.out;
        var captured = new ByteArrayOutputStream();
        System.setOut(new PrintStream(captured, true, StandardCharsets.UTF_8));
        try {
            var command = new CommandLine(new GenMain());
            command.setErr(new PrintWriter(new StringWriter()));
            return command.execute(args);
        } finally {
            System.setOut(original);
            output = captured.toString(StandardCharsets.UTF_8);
        }
    }

    private void writeConfig(String name, String serviceName) throws Exception {
        Files.createDirectories(configs);
        String bundled = new String(getClass().getClassLoader().getResourceAsStream("config.json").readAllBytes(),
                StandardCharsets.UTF_8);
        Files.writeString(configs.resolve(name + ".json"),
                bundled.replace("\"serviceName\"", "\"" + serviceName + "\""));
    }

    @SuppressWarnings("unchecked")
    private String sampleServiceName(Path folder) throws Exception {
        return (String) json.readValue(folder.resolve("input-file.json").toFile(), Map.class).get("service");
    }

    @Test void aNameIsWrittenToTheConfigsFolderAndNeverOverwritten() throws Exception {
        assertEquals(0, execute("-e", "acme"));
        Path written = configs.resolve("acme.json");
        assertTrue(Files.isRegularFile(written));
        Files.writeString(written, "edited");
        assertNotEquals(0, execute("-e", "acme.json"));
        assertEquals("edited", Files.readString(written));
    }

    @Test void anAbsolutePathIsWrittenExactlyThere() {
        Path target = temporary.resolve("elsewhere/team.json");
        assertEquals(0, execute("-e", target.toString()));
        assertTrue(Files.isRegularFile(target));
        assertFalse(Files.exists(configs.resolve("team.json")));
    }

    @Test void relativePathsAreRefusedForBothOptions() {
        assertNotEquals(0, execute("-e", "./acme.json"));
        assertNotEquals(0, execute("-e", "conf/acme"));
        assertNotEquals(0, execute("-g", "chenile-service", "-o", temporary.resolve("s").toString(), "-c", "conf/acme"));
        assertFalse(Files.exists(temporary.resolve("s/input-file.json")));
    }

    @Test void defaultJsonIsUsedWhenNoConfigIsGiven() throws Exception {
        Path folder = temporary.resolve("bundled");
        assertEquals(0, execute("-g", "chenile-service", "-o", folder.toString()));
        assertEquals("serviceName", sampleServiceName(folder));
        assertTrue(output.contains("Using the bundled configuration"), output);

        writeConfig("default", "fromDefault");
        folder = temporary.resolve("defaulted");
        assertEquals(0, execute("-g", "chenile-service", "-o", folder.toString()));
        assertEquals("fromDefault", sampleServiceName(folder));
        assertTrue(output.contains("Using the configuration " + configs.resolve("default.json")), output);
    }

    @Test void dashCTakesANameWithOrWithoutJsonOrAnAbsolutePath() throws Exception {
        writeConfig("default", "fromDefault");
        writeConfig("acme", "fromAcme");
        for (String config : new String[]{"acme", "acme.json", configs.resolve("acme.json").toString()}) {
            Path folder = temporary.resolve("acme-" + config.hashCode());
            assertEquals(0, execute("-g", "chenile-service", "-o", folder.toString(), "-c", config));
            assertEquals("fromAcme", sampleServiceName(folder));
        }
    }

    @Test void aMissingConfigIsAnError() {
        assertNotEquals(0, execute("-g", "chenile-service", "-o", temporary.resolve("m").toString(), "-c", "nosuch"));
        assertFalse(Files.exists(temporary.resolve("m/input-file.json")));
    }

    @Test void dashEWithDashGWritesTheConfigFirstAndBuildsTheSampleFromIt() throws Exception {
        writeConfig("default", "fromDefault");
        Path folder = temporary.resolve("orders");
        assertEquals(0, execute("-e", "acme", "-g", "chenile-service", "-o", folder.toString()));
        assertTrue(Files.isRegularFile(configs.resolve("acme.json")));
        assertEquals("serviceName", sampleServiceName(folder), "built from the new acme.json, not default.json");
        assertTrue(output.contains("Using the configuration " + configs.resolve("acme.json")), output);
    }

    @Test void dashGWithoutDashOWritesNoConfig() {
        assertNotEquals(0, execute("-e", "acme", "-g", "chenile-service"));
        assertFalse(Files.exists(configs.resolve("acme.json")));
    }
}
