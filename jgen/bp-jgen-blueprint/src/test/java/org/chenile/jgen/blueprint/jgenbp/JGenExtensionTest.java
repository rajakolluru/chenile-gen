package org.chenile.jgen.blueprint.jgenbp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.chenile.jgen.blueprints.BlueprintConfig;
import org.chenile.jgen.blueprints.BlueprintExecutor;
import org.chenile.jgen.blueprints.BlueprintInputService;
import org.chenile.jgen.blueprints.Registry;
import org.chenile.jgen.config.Config;
import org.chenile.jgen.config.ConfigProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** jgen-extension: a jgen-ext-NAME jar with extensions and no blueprint, tested through a src/test-only blueprint. */
class JGenExtensionTest {
    @TempDir Path output;
    private final Config config = new ConfigProvider().obtainDefaultConfig();

    private Path generate(Map<String, Object> inputs) throws Exception {
        BlueprintConfig blueprint = Registry.blueprints.get("jgen-extension");
        assertNotNull(blueprint, "listed in META-INF/blueprints.list");
        Map<String, Object> supplied = new HashMap<>(inputs);
        supplied.put("destFolder", output.toString());
        Map<String, Object> map = new HashMap<>(new BlueprintInputService().buildInputMap(blueprint, config, supplied));
        new BlueprintExecutor().execute(blueprint, config, map);
        return output.resolve("jgen-ext-" + inputs.get("extensionName"));
    }

    @Test void justAKebabCasePathTagByDefault() throws Exception {
        Path project = generate(Map.of("extensionName", "demo"));
        assertFalse(Files.exists(output.resolve("bp-demo")), "not a blueprint, so no bp- prefix");
        Path code = project.resolve("src/main/java/com/mycompany/myorg/demo");
        String tag = Files.readString(code.resolve("DemoKebabTag.java"));
        assertTrue(tag.startsWith("package com.mycompany.myorg.demo;"), tag);
        assertTrue(tag.contains("class DemoKebabTag implements PathTag"));
        assertTrue(tag.contains("return \"demo-kebab\";"));
        assertFalse(Files.exists(code.resolve("DemoPack.java")));
        assertFalse(Files.exists(code.resolve("DemoTemplateEngine.java")));

        Path services = project.resolve("src/main/resources/META-INF/services");
        assertEquals("com.mycompany.myorg.demo.DemoKebabTag",
                Files.readString(services.resolve("org.chenile.jgen.template.tags.PathTag")).trim());
        try (var files = Files.list(services)) { assertEquals(1, files.count()); }

        assertFalse(Files.exists(project.resolve("src/main/resources/META-INF/blueprint.json")),
                "the jar exposes no blueprint");
        Path sample = project.resolve("src/test/resources");
        var descriptor = new ObjectMapper().readTree(sample.resolve("META-INF/blueprint.json").toFile());
        assertEquals("demo-sample", descriptor.get("name").asText());
        assertEquals("[\"demo-kebab\"]", descriptor.get("requires").toString());
        assertFalse(descriptor.has("initHook"), "the test blueprint needs no Java");
        assertTrue(Files.isRegularFile(sample.resolve("demo-sample-template/__projectName__/++projectName++.md")),
                "left for the tag to rename when the test runs");
        assertFalse(Files.exists(sample.resolve("demo-sample-template/__projectName__/NOTES.md.demo")));

        String test = Files.readString(project.resolve("src/test/java/com/mycompany/myorg/demo/DemoExtensionTest.java"));
        assertTrue(test.contains("thePathTagNamesAFileAfterAnInput"));
        assertFalse(test.contains("theLanguagePackValidatesAndHelps"));

        String pom = Files.readString(project.resolve("pom.xml"));
        assertTrue(pom.contains("<artifactId>jgen-ext-demo</artifactId>"));
        assertTrue(pom.contains("<groupId>com.mycompany.myorg</groupId>"));
        assertTrue(pom.contains("<revision>0.1.0</revision>"));
        assertTrue(pom.contains("addDefaultImplementationEntries"));
        assertFalse(pom.contains("<artifactId>jgen</artifactId>"), "no jgen parent");
        assertFalse(Files.exists(project.resolve(".git")));
    }

    @Test void allThreeExtensions() throws Exception {
        Path project = generate(Map.of("extensionName", "demo", "languagePack", "y", "templateEngine", "y"));
        Path code = project.resolve("src/main/java/com/mycompany/myorg/demo");
        assertTrue(Files.readString(code.resolve("DemoPack.java")).contains("ValidationRule.of(\"DEMO_LABEL\""));
        assertTrue(Files.readString(code.resolve("DemoTemplateEngine.java")).contains("return \".demo\";"));
        Path services = project.resolve("src/main/resources/META-INF/services");
        assertEquals("com.mycompany.myorg.demo.DemoPack",
                Files.readString(services.resolve("org.chenile.jgen.ext.LanguagePack")).trim());
        assertEquals("com.mycompany.myorg.demo.DemoTemplateEngine",
                Files.readString(services.resolve("org.chenile.jgen.ext.TemplateEngine")).trim());

        Path sample = project.resolve("src/test/resources");
        var descriptor = new ObjectMapper().readTree(sample.resolve("META-INF/blueprint.json").toFile());
        assertEquals("[\"demo-kebab\", \"demo\", \"demo-subst\"]".replace(" ", ""),
                descriptor.get("requires").toString());
        boolean labelUsesTheRule = false;
        for (var field : descriptor.get("inputFields"))
            if ("label".equals(field.path("name").asText()) && "DEMO_LABEL".equals(field.path("validation").asText()))
                labelUsesTheRule = true;
        assertTrue(labelUsesTheRule, "an input checked by the pack's rule");
        assertTrue(Files.readString(sample.resolve("demo-sample-template/__projectName__/NOTES.md.demo"))
                .contains("${projectName|kebabCase}"), "left for the engine to render when the test runs");
        assertTrue(Files.readString(sample.resolve("demo-sample-template/__projectName__/README.md.mustache"))
                .contains("{{#demoLabel}}{{projectName}}{{/demoLabel}}"));

        String test = Files.readString(project.resolve("src/test/java/com/mycompany/myorg/demo/DemoExtensionTest.java"));
        assertTrue(test.contains("thePathTagNamesAFileAfterAnInput"));
        assertTrue(test.contains("theLanguagePackValidatesAndHelps"));
        assertTrue(test.contains("theTemplateEngineRendersItsFiles"));
    }

    @Test void atLeastOneExtensionIsRequired() {
        assertThrows(Exception.class, () -> generate(Map.of("extensionName", "demo", "pathTag", "n")));
    }

    @Test void moduleOfTheJgenBuildWhenAsked() throws Exception {
        Path project = generate(Map.of("extensionName", "demo", "buildInJgen", "y"));
        String pom = Files.readString(project.resolve("pom.xml"));
        assertTrue(pom.contains("<artifactId>jgen</artifactId>"));
        assertTrue(pom.contains("<version>${revision}</version>"));
        assertTrue(pom.contains("<relativePath>../pom.xml</relativePath>"));
        assertTrue(pom.contains("<artifactId>jgen-ext-demo</artifactId>"));
    }

    @Test void standaloneRepositoryHasAnExtensionReadme() throws Exception {
        Path project = generate(Map.of("extensionName", "demo", "standaloneRepo", "y", "githubRepository", "acme/jgen-ext-demo"));
        String readme = Files.readString(project.resolve("README.md"));
        assertTrue(readme.contains("# jgen-ext-demo"), readme);
        assertTrue(readme.contains("\"requires\": [\"demo-kebab\"]"), readme);
        assertTrue(Files.isRegularFile(project.resolve(".github/workflows/release.yml")));
        assertTrue(Files.isRegularFile(project.resolve(".gitignore")));
    }
}
