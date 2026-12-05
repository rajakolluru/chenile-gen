package org.chenile.jgen.cli.chain;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import org.chenile.jgen.blueprints.BlueprintConfig;
import org.chenile.jgen.blueprints.Registry;
import org.chenile.jgen.cli.CliContext;
import org.chenile.owiz.Command;

import static org.chenile.jgen.cli.InputCapture.captureOneOfMany;

/** Resolve a supplied blueprint or prompt for an installed one. */
public class SelectBlueprint implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        List<BlueprintConfig> list = List.copyOf(Registry.blueprints.values());
        if (list.isEmpty()) {
            System.err.println("No blueprints found!");
            context.stopped = true;
            return;
        }
        if (context.options.inputFile == null) {
            context.blueprint = captureBlueprint(context.scanner(), list);
            return;
        }
        context.suppliedInputs = readJson(context.options.inputFile);
        Object name = context.suppliedInputs.get("blueprint");
        if (name == null || name.toString().isBlank()) {
            System.err.println("No blueprints specified in the file. Quitting!");
            context.stopped = true;
            return;
        }
        context.blueprint = context.resolver().resolve(name.toString());
    }

    private Map<String, Object> readJson(File inputFile) {
        try {
            return new ObjectMapper().readValue(inputFile, Map.class);
        } catch (Exception e) {
            throw new RuntimeException("Cannot read the input file " + inputFile + ": " + e.getMessage(), e);
        }
    }

    private BlueprintConfig captureBlueprint(Scanner scanner,List<BlueprintConfig> list) {
        List<String> sList = list.stream().map(bp -> bp.description + " (" + bp.name + ")").toList();
        System.out.println("Registered Blueprints:");
        int c = captureOneOfMany(scanner,sList);
        return list.get(c-1);
    }
}
