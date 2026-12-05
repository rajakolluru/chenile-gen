package org.chenile.jgen.cli.bdd;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.When;
import io.cucumber.java.en.Then;
import org.chenile.jgen.cli.GenMain;
import org.chenile.jgen.blueprints.Registry;
import picocli.CommandLine;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class CliSteps {
    private final ObjectMapper json = new ObjectMapper();
    private Path temporary;
    private String previousHome;
    private InputStream originalIn;
    private PrintStream originalOut;
    private PrintStream originalErr;
    private int reads;
    private boolean closed;
    private int result;
    private String output;
    private String errors;
    private byte[] originalRecord;

    @Before
    public void isolateInvocation() throws Exception {
        temporary = Files.createTempDirectory("jgen-cli-flow-");
        previousHome = System.getProperty("jgen.home.dir");
        System.setProperty("jgen.home.dir", temporary.resolve("home").toString());
        originalIn = System.in;
        originalOut = System.out;
        originalErr = System.err;
        System.setIn(new InputStream() {
            @Override public int read() { reads++; return -1; }
            @Override public void close() { closed = true; }
        });
    }

    @After
    public void restoreInvocation() throws Exception {
        System.setIn(originalIn);
        System.setOut(originalOut);
        System.setErr(originalErr);
        if (previousHome == null) System.clearProperty("jgen.home.dir");
        else System.setProperty("jgen.home.dir", previousHome);
        try (var paths = Files.walk(temporary)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }

    @When("I run JGen with arguments")
    public void runArguments(String arguments) throws Exception {
        execute(json.readValue(arguments, String[].class));
    }

    private void execute(String... arguments) {
        var stdout = new ByteArrayOutputStream();
        var stderr = new ByteArrayOutputStream();
        var commandErrors = new StringWriter();
        try (var out = new PrintStream(stdout, true, StandardCharsets.UTF_8);
             var err = new PrintStream(stderr, true, StandardCharsets.UTF_8)) {
            System.setOut(out);
            System.setErr(err);
            var command = new CommandLine(new GenMain());
            command.setErr(new PrintWriter(commandErrors));
            result = command.execute(arguments);
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
            output = stdout.toString(StandardCharsets.UTF_8) + stderr.toString(StandardCharsets.UTF_8);
            errors = commandErrors.toString();
        }
    }

    @Then("JGen succeeds and prints {string}")
    public void succeeds(String expected) {
        assertEquals(0, result, errors);
        assertTrue(output.contains(expected), output);
    }

    @Then("JGen fails and reports {string}")
    public void fails(String expected) {
        assertNotEquals(0, result);
        assertTrue(errors.contains(expected), errors);
    }

    @Then("JGen does not read or close standard input")
    public void leavesInputAlone() {
        assertEquals(0, reads);
        assertFalse(closed);
    }

    @Then("no configuration or sample is written")
    public void noUnrelatedWrites() {
        assertFalse(Files.exists(temporary.resolve("home/configs/unused.json")));
        assertFalse(Files.exists(temporary.resolve("samples")));
    }

    @Given("a service input file")
    public void validInput() throws Exception {
        writeInput("1.0.0");
    }

    @Given("a service input file with an invalid version")
    public void invalidInput() throws Exception {
        writeInput("bad version!");
    }

    private void writeInput(String version) throws Exception {
        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("blueprint", "chenile-service");
        inputs.put("service", "demo");
        inputs.put("serviceVersion", version);
        inputs.put("destFolder", temporary.resolve("output").toString());
        inputs.put("security", false);
        inputs.put("jpa", false);
        inputs.put("cloudSwitchEnabled", false);
        inputs.put("enableMCP", false);
        json.writeValue(temporary.resolve("input.json").toFile(), inputs);
    }

    @Given("an input file without a blueprint")
    public void missingBlueprint() throws Exception {
        Files.writeString(temporary.resolve("input.json"), "{}");
    }

    @When("I generate the service from the input file")
    public void generate() {
        execute("-f", temporary.resolve("input.json").toString());
    }

    @Then("the generated service has a generation record")
    public void generationRecord() {
        assertEquals(0, result, errors);
        assertTrue(Files.isRegularFile(temporary.resolve("output/demo/.jgen/generation.json")));
    }

    @When("I regenerate the service with lower priority sample options")
    public void regenerate() throws Exception {
        originalRecord = Files.readAllBytes(temporary.resolve("output/demo/.jgen/generation.json"));
        execute("-r", temporary.resolve("output/demo").toString(), "--into", temporary.resolve("regenerated").toString(),
                "-g", "missing", "-o", temporary.resolve("samples").toString(), "-e", "unused");
    }

    @Then("regeneration writes a separate project and comparison report")
    public void regenerationReport() throws Exception {
        assertTrue(Files.isRegularFile(temporary.resolve("regenerated/demo/.jgen/generation.json")));
        assertTrue(Files.isRegularFile(temporary.resolve("regenerated/demo.regeneration.json")));
        assertArrayEquals(originalRecord, Files.readAllBytes(temporary.resolve("output/demo/.jgen/generation.json")));
    }

    @Given("interactive answers selecting a named configuration and service blueprint")
    public void interactiveAnswers() throws Exception {
        Path configs = temporary.resolve("home/configs");
        Files.createDirectories(configs);
        try (var bundled = getClass().getClassLoader().getResourceAsStream("config.json")) {
            Files.write(configs.resolve("team.json"), bundled.readAllBytes());
        }
        int blueprint = List.copyOf(Registry.blueprints.keySet()).indexOf("chenile-service") + 1;
        assertTrue(blueprint > 0);
        String answers = "2\n" + blueprint + "\ndemo\n1.0.0\n" + temporary.resolve("output")
                + "\nn\nn\nn\nn\nn\nn\n";
        System.setIn(new ByteArrayInputStream(answers.getBytes(StandardCharsets.UTF_8)) {
            @Override public void close() { closed = true; }
        });
    }

    @When("I generate the service interactively")
    public void interactiveGeneration() {
        execute();
    }

    @Then("JGen leaves interactive standard input open")
    public void interactiveInputRemainsOpen() {
        assertFalse(closed);
    }

    @Then("no service project is written")
    public void noProject() {
        assertFalse(Files.exists(temporary.resolve("output")));
    }
}
