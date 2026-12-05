package org.chenile.jgen.cli.chain;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.text.StringSubstitutor;
import org.chenile.jgen.blueprints.BlueprintSampleEmitter;
import org.chenile.jgen.blueprints.model.FieldType;
import org.chenile.jgen.blueprints.model.InputField;
import org.chenile.jgen.cli.CliContext;
import org.chenile.owiz.Command;

/** Build the sample contract and delegate companion content to the blueprint. */
public class EmitSampleInputs implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        Map<String, Object> expectedMap = new HashMap<>();
        expectedMap.put("blueprint", context.options.generateBluePrint);
        for (InputField field : context.blueprint.inputFields) {
            expectedMap.put(field.name, (field.type == FieldType.RECORD_ARRAY || field.type == FieldType.POM_Dependencies) ? List.of() : resolveDefaultValue(field, context.configMap));
        }
        Path folder = context.options.outputFolder.toPath().toAbsolutePath().normalize();
        if (Files.exists(folder) && !Files.isDirectory(folder))
            throw new IllegalArgumentException("The -o destination must be a folder: " + folder);
        Files.createDirectories(folder);
        File destination = folder.resolve("input-file.json").toFile();
        BlueprintSampleEmitter.emit(context.blueprint, destination.toPath(), expectedMap);

        String s = new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(expectedMap);
        try (FileWriter writer = new FileWriter(destination)) {
            writer.write(s);
            System.out.println("The file " + destination + " generated successfully with the inputs expected from blueprint " + context.options.generateBluePrint);
        } catch (IOException e) {
            throw new IOException("Cannot write blueprint input file: " + destination, e);
        }
    }

    public String resolveDefaultValue(InputField field, Map<String, Object> configMap) {
        if (field.defaultValue == null || field.defaultValue.isEmpty()) {
            return null;
        }
        if (configMap == null || configMap.isEmpty()) {
            return field.defaultValue;
        }
        // Sample inputs may still reference fields the user has not supplied.
        // Validate only when those inputs are captured for actual generation.
        return new StringSubstitutor(configMap).replace(field.defaultValue);
    }
}
