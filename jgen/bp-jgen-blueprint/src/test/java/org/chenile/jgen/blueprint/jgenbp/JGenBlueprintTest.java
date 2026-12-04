package org.chenile.jgen.blueprint.jgenbp;

import org.chenile.jgen.blueprints.BlueprintConfig;
import org.chenile.jgen.blueprints.BlueprintExecutor;
import org.chenile.jgen.blueprints.BlueprintInputService;
import org.chenile.jgen.blueprints.Registry;
import org.chenile.jgen.config.Config;
import org.chenile.jgen.config.ConfigProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JGenBlueprintTest {
    @TempDir Path output;
    private final Config config = new ConfigProvider().obtainDefaultConfig();

    private Path generate(Map<String, Object> inputs) throws Exception {
        BlueprintConfig blueprint = Registry.blueprints.get("jgen-blueprint");
        Map<String, Object> supplied = new HashMap<>(inputs);
        supplied.put("destFolder", output.toString());
        Map<String, Object> map = new HashMap<>(new BlueprintInputService().buildInputMap(blueprint, config, supplied));
        new BlueprintExecutor().execute(blueprint, config, map);
        return output.resolve("bp-" + inputs.get("blueprintName"));
    }

    @Test void moduleForTheChenileGenBuildByDefault() throws Exception {
        Path project = generate(Map.of("blueprintName", "demo"));
        String pom = Files.readString(project.resolve("pom.xml"));
        assertTrue(pom.contains("<artifactId>jgen</artifactId>"), "parent is the jgen build");
        assertFalse(Files.exists(project.resolve(".gitignore")));
        assertFalse(Files.exists(project.resolve(".github")));
        assertFalse(Files.exists(project.resolve(".git")));
        assertStarterBlueprint(project);
    }

    @Test void standaloneRepositoryReadyToPush() throws Exception {
        Path project = generate(Map.of("blueprintName", "demo", "standaloneRepo", "y",
                "groupId", "com.acme", "blueprintVersion", "1.0.0", "githubRepository", "acme/jgen-demo"));
        String pom = Files.readString(project.resolve("pom.xml"));
        assertTrue(pom.contains("<groupId>com.acme</groupId>"));
        assertTrue(pom.contains("<revision>1.0.0</revision>"));
        assertTrue(pom.contains("<scope>provided</scope>"));
        assertFalse(pom.contains("<artifactId>jgen</artifactId>"), "no parent");
        assertTrue(Files.isRegularFile(project.resolve(".gitignore")));
        assertTrue(Files.isRegularFile(project.resolve(".github/workflows/release.yml")));
        assertTrue(Files.readString(project.resolve("README.md")).contains("jgen -g github:acme/jgen-demo"));
        assertStarterBlueprint(project);

        if (gitAvailable()) {
            assertTrue(Files.isDirectory(project.resolve(".git")), "a local repository");
            if (git(project, "rev-parse", "--verify", "HEAD").exit == 0) {
                assertEquals("1", git(project, "rev-list", "--count", "HEAD").out.trim());
                assertEquals("main", git(project, "rev-parse", "--abbrev-ref", "HEAD").out.trim());
                assertEquals(".jgen/generation.json", git(project, "ls-files", ".jgen/generation.json").out.trim(),
                        "the generation record is part of the first commit");
            }
        }
    }

    @Test void noExtensionsUnlessAskedFor() throws Exception {
        Path project = generate(Map.of("blueprintName", "demo"));
        Path code = project.resolve("src/main/java/org/chenile/jgen/blueprint/demo");
        assertFalse(Files.exists(code.resolve("DemoKebabTag.java")));
        assertFalse(Files.exists(code.resolve("DemoPack.java")));
        assertFalse(Files.exists(code.resolve("DemoTemplateEngine.java")));
        assertFalse(Files.exists(project.resolve("src/main/resources/META-INF/services")));
        String descriptor = Files.readString(project.resolve("src/main/resources/META-INF/blueprint.json"));
        assertFalse(descriptor.contains("requires"), descriptor);
        new ObjectMapper().readTree(descriptor);                       // still valid JSON
    }

    @Test void generatesTheThreeSampleExtensionsWithTemplatesThatUseThem() throws Exception {
        Path project = generate(Map.of("blueprintName", "demo", "standaloneRepo", "y", "groupId", "com.acme",
                "pathTag", "y", "languagePack", "y", "templateEngine", "y"));
        Path code = project.resolve("src/main/java/org/chenile/jgen/blueprint/demo");
        Path services = project.resolve("src/main/resources/META-INF/services");
        Path template = project.resolve("src/main/resources/demo-template/__projectName__");

        String tag = Files.readString(code.resolve("DemoKebabTag.java"));
        assertTrue(tag.contains("class DemoKebabTag implements PathTag"));
        assertTrue(tag.contains("return \"demo-kebab\";"));
        String pack = Files.readString(code.resolve("DemoPack.java"));
        assertTrue(pack.contains("ValidationRule.of(\"DEMO_LABEL\""));
        assertTrue(pack.contains("Map.of(\"demoLabel\""));
        String engine = Files.readString(code.resolve("DemoTemplateEngine.java"));
        assertTrue(engine.contains("return \".demo\";"));
        assertTrue(engine.contains("return \"demo-subst\";"));

        assertEquals("org.chenile.jgen.blueprint.demo.DemoKebabTag",
                Files.readString(services.resolve("org.chenile.jgen.template.tags.PathTag")).trim());
        assertEquals("org.chenile.jgen.blueprint.demo.DemoPack",
                Files.readString(services.resolve("org.chenile.jgen.ext.LanguagePack")).trim());
        assertEquals("org.chenile.jgen.blueprint.demo.DemoTemplateEngine",
                Files.readString(services.resolve("org.chenile.jgen.ext.TemplateEngine")).trim());
        assertTrue(Files.isRegularFile(project.resolve("src/main/resources/META-INF/blueprint.json")),
                "the services folders merge into the existing META-INF");

        assertTrue(Files.isRegularFile(template.resolve("++projectName++.md")), "left for the generated blueprint's tag");
        assertTrue(Files.readString(template.resolve("NOTES.md.demo")).contains("${projectName|kebabCase}"),
                "left for the generated blueprint's engine");

        var descriptor = new ObjectMapper().readTree(project.resolve("src/main/resources/META-INF/blueprint.json").toFile());
        assertEquals("[\"demo-kebab\",\"demo\",\"demo-subst\"]", descriptor.get("requires").toString());
        boolean labelUsesTheRule = false;
        for (var field : descriptor.get("inputFields"))
            if ("label".equals(field.path("name").asText()) && "DEMO_LABEL".equals(field.path("validation").asText()))
                labelUsesTheRule = true;
        assertTrue(labelUsesTheRule, "an input checked by the pack's rule");

        String readme = Files.readString(template.resolve("README.md.mustache"));
        assertTrue(readme.contains("{{#demoLabel}}{{projectName}}{{/demoLabel}}"), readme);
        assertTrue(Files.readString(project.resolve("README.md")).contains("## Extensions in this jar"));
        assertTrue(Files.readString(project.resolve("pom.xml")).contains("addDefaultImplementationEntries"));
        String test = Files.readString(project.resolve("src/test/java/org/chenile/jgen/blueprint/demo/DemoBlueprintTest.java"));
        assertTrue(test.contains("thePathTagNamesAFileAfterAnInput"));
        assertTrue(test.contains("theLanguagePackValidatesAndHelps"));
        assertTrue(test.contains("theTemplateEngineRendersItsFiles"));
    }

    @Test void onlyTheChosenExtensionIsRequired() throws Exception {
        Path project = generate(Map.of("blueprintName", "demo", "templateEngine", "y"));
        var descriptor = new ObjectMapper().readTree(project.resolve("src/main/resources/META-INF/blueprint.json").toFile());
        assertEquals("[\"demo-subst\"]", descriptor.get("requires").toString());
        assertFalse(Files.exists(project.resolve("src/main/java/org/chenile/jgen/blueprint/demo/DemoPack.java")));
    }

    @Test void rejectsAMalformedRepositoryName() {
        assertThrows(Exception.class, () -> generate(Map.of("blueprintName", "demo", "standaloneRepo", "y",
                "githubRepository", "not a repo")));
    }

    private static void assertStarterBlueprint(Path project) throws Exception {
        Path template = project.resolve("src/main/resources/demo-template/__projectName__");
        assertTrue(Files.readString(template.resolve("README.md.mustache")).contains("{{ProjectName}}"),
                "the starter template keeps its own Mustache tags");
        assertTrue(Files.isRegularFile(template.resolve("%%includeExtras=true%%/EXTRAS.md.mustache")));
        assertTrue(Files.isRegularFile(project.resolve("src/test/java/org/chenile/jgen/blueprint/demo/DemoBlueprintTest.java")));
        assertTrue(Files.readString(project.resolve("src/main/resources/META-INF/blueprint.json"))
                .contains("\"templateFolder\": \"demo-template\""));
    }

    private record Result(int exit, String out) { }

    private static boolean gitAvailable() {
        try { return git(Path.of("."), "--version").exit == 0; } catch (Exception e) { return false; }
    }

    private static Result git(Path dir, String... args) throws Exception {
        String[] command = new String[args.length + 1];
        command[0] = "git";
        System.arraycopy(args, 0, command, 1, args.length);
        Process process = new ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(true).start();
        String out = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Result(process.waitFor(), out);
    }
}
