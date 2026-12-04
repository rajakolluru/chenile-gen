package org.chenile.jgen.blueprint.jgenbp;

import org.chenile.jgen.blueprints.BlueprintConfig;
import org.chenile.jgen.blueprints.InitHook;
import org.chenile.jgen.ext.Extensions;
import org.chenile.jgen.util.CapUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The blueprint that writes blueprints. With {@code standaloneRepo} it produces a self-contained project and sets
 * {@code initGit}, so JGen makes it a local Git repository; {@code githubRepository} (the blueprint's
 * {@code gitRepositoryField}) becomes its {@code origin} remote when given.
 */
public class InitJGenBlueprint implements InitHook {

    /**
     * The starter template of the generated blueprint contains a %%includeExtras=true%% folder. Stored under that
     * name, this blueprint's own conditional processor would act on it, so it is stored as if-includeExtras and
     * renamed after generation. (Dotfiles such as .gitignore need no help: they are stored as _DoT_gitignore, which
     * JGen's dot-replacer turns into .gitignore.)
     */
    static final String EXTRAS_PLACEHOLDER = "if-includeExtras";
    static final String EXTRAS_FOLDER = "%%includeExtras=true%%";

    @Override
    public void init(BlueprintConfig blueprintConfig) {
        blueprintConfig.postInputCaptureHook = (Map<String,Object> map) -> {
            String blueprintName = (String)map.get("blueprintName");
            map.put("BlueprintName", CapUtils.capitalizeFirst(blueprintName));
            // A standalone blueprint is generated as its own Git repository (JGen's git-initializer step).
            map.put("initGit", Boolean.TRUE.equals(map.get("standaloneRepo")));
            // A standalone blueprint compiles against the JGen that generated it (org.chenile.jgen:jgen-base).
            map.putIfAbsent("jgenVersion", org.chenile.jgen.util.JgenVersion.current());
            addExtensionNames(map, blueprintName);
        };
        blueprintConfig.postProcessHook = (Map<String,Object> map) -> {
            Path project = projectFolder(map);
            try {
                Path extras = project.resolve("src/main/resources")
                        .resolve(map.get("blueprintName") + "-template/__projectName__");
                if (Files.isDirectory(extras.resolve(EXTRAS_PLACEHOLDER)))
                    Files.move(extras.resolve(EXTRAS_PLACEHOLDER), extras.resolve(EXTRAS_FOLDER));
            } catch (IOException e) {
                throw new UncheckedIOException("Cannot finish " + project, e);
            }
        };
        // Runs after JGen's git-initializer: add the blueprint-specific release step to its instructions.
        blueprintConfig.finalHook = (Map<String,Object> map) -> {
            if (!Boolean.TRUE.equals(map.get("gitCommitted"))) return;
            Object repository = map.get("githubRepository");
            String repo = repository == null || repository.toString().isBlank()
                    ? "<owner>/jgen-" + map.get("blueprintName") : repository.toString();
            String g = "git -C " + projectFolder(map);
            Object version = map.get("blueprintVersion");
            System.out.println("Release it (after pushing): " + g + " tag " + version + " && " + g + " push origin " + version
                    + "\nThen anyone can use it with: jgen -g github:" + repo);
        };
    }

    /**
     * Names for the sample extensions. Extension names are unique across all kinds, and rule and helper names across
     * all packs, so each is derived from the blueprint name: for "demo", path tag demo-kebab, language pack demo
     * (rule DEMO_LABEL, helper demoLabel) and template engine demo-subst for ".demo" files.
     */
    static void addExtensionNames(Map<String, Object> map, String blueprintName) {
        boolean pathTag = Boolean.TRUE.equals(map.get("pathTag"));
        boolean languagePack = Boolean.TRUE.equals(map.get("languagePack"));
        boolean templateEngine = Boolean.TRUE.equals(map.get("templateEngine"));
        map.put("tagName", blueprintName.toLowerCase() + "-kebab");
        map.put("packName", blueprintName.toLowerCase());
        map.put("ruleName", Extensions.helpers().get("upperSnakeCase").apply(blueprintName) + "_LABEL");
        map.put("helperName", blueprintName + "Label");
        map.put("engineName", blueprintName.toLowerCase() + "-subst");
        map.put("engineExt", blueprintName.toLowerCase());

        List<String> required = new ArrayList<>();
        if (pathTag) required.add((String) map.get("tagName"));
        if (languagePack) required.add((String) map.get("packName"));
        if (templateEngine) required.add((String) map.get("engineName"));
        map.put("anyExtension", !required.isEmpty());
        map.put("requiresJson", String.join(", ", required.stream().map(name -> "\"" + name + "\"").toList()));
        if (!required.isEmpty()) map.put("firstExtension", required.get(0));
    }

    static Path projectFolder(Map<String, Object> map) {
        return Path.of(String.valueOf(map.get("destFolder"))).toAbsolutePath().normalize()
                .resolve("bp-" + map.get("blueprintName"));
    }
}
