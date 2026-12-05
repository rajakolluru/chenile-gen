package org.chenile.jgen.cli;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.chenile.jgen.blueprints.BlueprintInputService;
import org.chenile.jgen.blueprints.Registry;
import org.chenile.jgen.config.ConfigProvider;
import org.chenile.jgen.blueprint.process.config.ProcessDefinitionConfigurator;
import org.chenile.jgen.blueprint.process.config.ScheduleSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.StringWriter;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CompanionSampleEmissionTest {
    @TempDir Path temporary;
    private final ObjectMapper json = new ObjectMapper();

    private int execute(String... args) {
        var command = new CommandLine(new GenMain());
        command.setErr(new PrintWriter(new StringWriter()));
        return command.execute(args);
    }

    @SuppressWarnings("unchecked")
    private Map<String,Object> read(Path path) throws Exception { return json.readValue(path.toFile(), Map.class); }

    @Test void processCompanionsAndInputAreWrittenTogetherIntoTheEmitFolder() throws Exception {
        Path folder = temporary.resolve("nested/process-specs");
        Path output = folder.resolve("input-file.json");
        assertEquals(0, execute("-g","chenile-process-management","-o",folder.toString()));
        var inputs = read(output);
        Path definitions = Path.of(inputs.get("processSpec").toString());
        Path schedules = Path.of(inputs.get("scheduleSpec").toString());
        assertEquals(folder.resolve("input-file-processSpec.json"), definitions);
        assertEquals(folder.resolve("input-file-scheduleSpec.json"), schedules);
        inputs.putAll(new ConfigProvider().getConfigAsMap(new ConfigProvider().obtainDefaultConfig()));
        inputs.put("application","example");
        var configurator = new ProcessDefinitionConfigurator(inputs);
        try (var stream = Files.newInputStream(definitions)) { configurator.read(stream); }
        List<ScheduleSpec> specs;
        try (var stream = Files.newInputStream(schedules)) { specs = List.of(json.readValue(stream, ScheduleSpec[].class)); }
        assertDoesNotThrow(() -> configurator.validateSchedules(specs));
        assertEquals(2, configurator.processes.processMap.size());
        assertFalse(specs.get(0).enabled);
        assertTrue(configurator.outputFields("item").stream().anyMatch(field -> "processed".equals(field.get("name"))));
    }

    @Test void customStmEmitterProvidesParseableWorkflowInTheEmitFolder() throws Exception {
        Path folder = temporary.resolve("workflow-specs");
        Path output = folder.resolve("input-file.json");
        assertEquals(0, execute("-g","wfcustom","-o",folder.toString()));
        var input = read(output);
        Path xml = Path.of(input.get("xmlFile").toString());
        assertEquals(folder.resolve("input-file-xmlFile.xml"),xml);
        var provider = new ConfigProvider();
        input.put("service","example");
        var blueprint = Registry.blueprints.get("wfcustom");
        var prepared = new BlueprintInputService().buildInputMap(blueprint, provider.obtainDefaultConfig(), input);
        blueprint.postInputCaptureHook.accept(prepared);
        assertNotNull(prepared.get("workflow"));
        assertNotNull(prepared.get("testcases"));
    }

    @Test void gWithoutOutputFolderIsRejected() {
        assertNotEquals(0, execute("-g","chenile-process-management"));
    }

    @Test void outputFolderWithBlueprintWithoutFileInputsStillEmitsItsMainInput() throws Exception {
        Path folder = temporary.resolve("service-input");
        Path output = folder.resolve("input-file.json");
        assertEquals(0, execute("-g","chenile-service","-o",folder.toString()));
        assertEquals("chenile-service",read(output).get("blueprint"));
        try (var files = Files.list(folder)) { assertEquals(1,files.count()); }
    }

    @Test void refusesExistingCompanionsBeforeEmittingAnythingElse() throws Exception {
        Path folder = temporary.resolve("specs");
        Files.createDirectories(folder);
        Path output = folder.resolve("input-file.json");
        Path existing = Files.writeString(folder.resolve("input-file-scheduleSpec.json"),"keep");
        assertNotEquals(0, execute("-g","chenile-process-management","-o",folder.toString()));
        assertEquals("keep",Files.readString(existing));
        assertFalse(Files.exists(output));
        assertFalse(Files.exists(folder.resolve("input-file-processSpec.json")));
    }

    @Test void rejectsMissingOrNonFolderOutputPaths() throws Exception {
        assertNotEquals(0, execute("-g","chenile-process-management","-o"));
        Path file = Files.writeString(temporary.resolve("two.json"),"keep");
        assertNotEquals(0, execute("-g","chenile-process-management","-o",file.toString()));
        assertEquals("keep",Files.readString(file));
    }

    @Test void refusesToOverwriteTheMainInputFile() throws Exception {
        Path folder = temporary.resolve("workflow");
        Files.createDirectories(folder);
        Path output = Files.writeString(folder.resolve("input-file.json"),"keep");
        assertNotEquals(0, execute("-g","wfcustom","-o",folder.toString()));
        assertEquals("keep",Files.readString(output));
        assertFalse(Files.exists(folder.resolve("input-file-xmlFile.xml")));
    }
}
