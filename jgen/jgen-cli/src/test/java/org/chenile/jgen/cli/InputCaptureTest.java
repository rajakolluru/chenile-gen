package org.chenile.jgen.cli;

import org.chenile.jgen.cli.chain.EmitSampleInputs;
import org.chenile.jgen.cli.chain.CollectInputs;

import org.junit.jupiter.api.Test;
import org.chenile.jgen.blueprints.model.FieldType;
import org.chenile.jgen.blueprints.model.InputField;

import java.util.List;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InputCaptureTest {

    @Test
    void generatedBlueprintDefaultsResolveConfigVariables() {
        Map<String, Object> configMap = new HashMap<>();
        configMap.put("defaultDestFolder", "./output");

        InputField field = new InputField();
        field.name = "destFolder";
        field.type = FieldType.STRING;
        field.description = "Destination Folder";
        field.defaultValue = "${defaultDestFolder}";

        assertEquals("./output", new EmitSampleInputs().resolveDefaultValue(field, configMap));
    }

    @Test
    void booleanInputsAreNormalizedToRealBooleans() {
        InputField field = new InputField();
        field.name = "security";
        field.type = FieldType.BOOLEAN;
        field.description = "Enable Security";

        assertEquals(Boolean.TRUE, new CollectInputs().normalizeFieldValue(field, "y"));
        assertEquals(Boolean.FALSE, new CollectInputs().normalizeFieldValue(field, "n"));
    }

    @Test
    void defaultValueCanReferenceEarlierCapturedField() {
        Map<String, Object> resolutionMap = new HashMap<>();
        resolutionMap.put("monolith", "agent");

        InputField field = new InputField();
        field.name = "mcpServerName";
        field.type = FieldType.STRING;
        field.description = "MCP server name";
        field.defaultValue = "${monolith}";

        String value = (String) InputCapture.captureField(field, resolutionMap, null, Map.of());

        assertEquals("agent", value);
    }

    @Test
    void inputMapValueCanReferenceEarlierCapturedField() {
        Map<String, Object> resolutionMap = new HashMap<>();
        resolutionMap.put("monolith", "agent");

        InputField field = new InputField();
        field.name = "mcpInstructions";
        field.type = FieldType.STRING;
        field.description = "MCP instructions";
        field.defaultValue = "ignored";

        String value = (String) InputCapture.captureField(
                field,
                resolutionMap,
                null,
                Map.of("mcpInstructions", "This server exposes MCP tools from the ${monolith} mini monolith"));

        assertEquals("This server exposes MCP tools from the agent mini monolith", value);
    }

    @Test
    void recordArrayInputMapSupportsDependencies() {
        Map<String, Object> resolutionMap = new HashMap<>();
        InputField field = dependencyField();

        List<Map<String,Object>> value = (List<Map<String, Object>>) InputCapture.captureField(
                field,
                resolutionMap,
                null,
                Map.of("dependencies", List.of(Map.of(
                        "dependencyName", "service-registry-delegate",
                        "dependencyGroup", "org.chenile",
                        "dependencyVersion", "2.1.20"
                ))));

        assertEquals(1, value.size());
        assertEquals("service-registry-delegate", value.get(0).get("dependencyName"));
        assertEquals("org.chenile", value.get(0).get("dependencyGroup"));
        assertEquals("2.1.20", value.get(0).get("dependencyVersion"));
    }

    @Test
    void recordArrayRejectsGroupOrVersionWithoutName() {
        Map<String, Object> resolutionMap = new HashMap<>();
        InputField field = dependencyField();

        assertThrows(RuntimeException.class, () -> InputCapture.captureField(
                field,
                resolutionMap,
                null,
                Map.of("dependencies", List.of(Map.of(
                        "dependencyGroup", "org.chenile",
                        "dependencyVersion", "2.1.20"
                )))));
    }

    @Test void capturesStructuredPomInputsFromFilesAndInteractiveAnswers() {
        InputField parent = new InputField(); parent.name = "super_pom"; parent.type = FieldType.SuperPOM;
        Map<String, Object> value = (Map<String, Object>) InputCapture.captureField(parent, Map.of(),
                new java.util.Scanner("y\nexample\nparent\n1.0.0\n\n"), null);
        assertEquals("parent", value.get("artifactId")); assertEquals("", value.get("relativePath"));
        assertEquals(value, InputCapture.captureField(parent, Map.of(), null, Map.of("super_pom", value)));
        assertNull(InputCapture.captureField(parent, Map.of(), new java.util.Scanner(""), null));
        InputField dependencies = new InputField(); dependencies.name = "dependencies"; dependencies.type = FieldType.POM_Dependencies;
        var rows = (List<Map<String, Object>>) InputCapture.captureField(dependencies, Map.of(),
                new java.util.Scanner("y\nexample\nlibrary\n1.0.0\nn\n"), null);
        assertEquals("library", rows.get(0).get("artifactId"));
        assertEquals(List.of(), InputCapture.captureField(dependencies, Map.of(), new java.util.Scanner(""), null));
    }

    private InputField dependencyField() {
        InputField field = new InputField();
        field.name = "dependencies";
        field.type = FieldType.RECORD_ARRAY;
        field.description = "Additional Maven dependencies";

        InputField name = new InputField();
        name.name = "dependencyName";
        name.type = FieldType.STRING;
        name.description = "Dependency artifactId";

        InputField group = new InputField();
        group.name = "dependencyGroup";
        group.type = FieldType.STRING;
        group.description = "Dependency groupId";

        InputField version = new InputField();
        version.name = "dependencyVersion";
        version.type = FieldType.STRING;
        version.description = "Dependency version";

        field.childFields = List.of(name, group, version);
        return field;
    }
}
