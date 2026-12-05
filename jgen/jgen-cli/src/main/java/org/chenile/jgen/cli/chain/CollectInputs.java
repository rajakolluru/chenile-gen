package org.chenile.jgen.cli.chain;

import java.util.HashMap;
import org.chenile.jgen.blueprints.BlueprintInputService;
import org.chenile.jgen.blueprints.model.FieldType;
import org.chenile.jgen.blueprints.model.InputField;
import org.chenile.jgen.cli.CliContext;
import org.chenile.owiz.Command;

import static org.chenile.jgen.cli.InputCapture.captureField;

/** Capture visible fields in declaration order and normalize their values. */
public class CollectInputs implements Command<CliContext> {
    @Override
    public void execute(CliContext context) throws Exception {
        context.inputs = new HashMap<>(context.configMap);
        BlueprintInputService inputService = new BlueprintInputService();
        for (InputField field : context.blueprint.inputFields) {
            if (!inputService.isVisible(field, context.inputs)) continue;
            Object value = captureField(field, context.inputs,
                    context.suppliedInputs == null ? context.scanner() : null, context.suppliedInputs);
            context.inputs.put(field.name, normalizeFieldValue(field, value));
        }
    }

    public Object normalizeFieldValue(InputField field, Object value) {
        if (field.type != FieldType.BOOLEAN) {
            return value;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        return "y".equalsIgnoreCase(value.toString()) || "true".equalsIgnoreCase(value.toString());
    }
}
