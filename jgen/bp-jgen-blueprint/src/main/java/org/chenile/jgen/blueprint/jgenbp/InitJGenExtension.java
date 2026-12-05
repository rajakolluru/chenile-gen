package org.chenile.jgen.blueprint.jgenbp;

import org.chenile.jgen.blueprints.BlueprintConfig;
import org.chenile.jgen.blueprints.InitHook;
import org.chenile.jgen.ext.Extensions;
import org.chenile.jgen.util.CapUtils;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The jgen-extension blueprint: a jgen-ext-NAME jar with a path tag, a language pack and/or a template engine. The
 * jar exposes no blueprint. Its tests use a sample blueprint that lives only under src/test, so the extensions are
 * exercised the way JGen uses them without anything but the extensions being shipped.
 *
 * <p>Like jgen-blueprint, it produces a self-contained Maven project (groupId and package from com.company.org) unless
 * {@code buildInJgen} asks for a module of chenile-gen/jgen, and {@code standaloneRepo} adds a Git repository.</p>
 */
public class InitJGenExtension implements InitHook {

    @Override
    public void init(BlueprintConfig blueprintConfig) {
        blueprintConfig.postInputCaptureHook = (Map<String, Object> map) -> {
            String extensionName = (String) map.get("extensionName");
            map.put("ExtensionName", CapUtils.capitalizeFirst(extensionName));
            if (Boolean.TRUE.equals(map.get("buildInJgen"))) map.put("standaloneRepo", Boolean.FALSE);
            map.put("initGit", Boolean.TRUE.equals(map.get("standaloneRepo")));
            map.putIfAbsent("jgenVersion", org.chenile.jgen.util.JgenVersion.current());
            addExtensionNames(map, extensionName);
            if (!Boolean.TRUE.equals(map.get("anyExtension")))
                throw new IllegalArgumentException("Choose at least one extension: pathTag, languagePack or templateEngine");
        };
        blueprintConfig.finalHook = (Map<String, Object> map) -> {
            if (!Boolean.TRUE.equals(map.get("gitCommitted"))) return;
            String g = "git -C " + projectFolder(map);
            Object version = map.get("extensionVersion");
            System.out.println("Release it (after pushing): " + g + " tag " + version + " && " + g + " push origin " + version
                    + "\nThen install the released jar into ~/.jgen/blueprints, and name its extensions in a blueprint's \"requires\".");
        };
    }

    /**
     * Names for the extensions. Extension names are unique across all kinds, and rule and helper names across all
     * packs, so each is derived from the extension name: for "demo", path tag demo-kebab, language pack demo (rule
     * DEMO_LABEL, helper demoLabel) and template engine demo-subst for ".demo" files.
     */
    void addExtensionNames(Map<String, Object> map, String extensionName) {
        map.put("tagName", extensionName.toLowerCase() + "-kebab");
        map.put("packName", extensionName.toLowerCase());
        map.put("ruleName", Extensions.helpers().get("upperSnakeCase").apply(extensionName) + "_LABEL");
        map.put("helperName", extensionName + "Label");
        map.put("engineName", extensionName.toLowerCase() + "-subst");
        map.put("engineExt", extensionName.toLowerCase());

        List<String> chosen = new ArrayList<>();
        if (Boolean.TRUE.equals(map.get("pathTag"))) chosen.add((String) map.get("tagName"));
        if (Boolean.TRUE.equals(map.get("languagePack"))) chosen.add((String) map.get("packName"));
        if (Boolean.TRUE.equals(map.get("templateEngine"))) chosen.add((String) map.get("engineName"));
        map.put("anyExtension", !chosen.isEmpty());
        map.put("requiresJson", String.join(", ", chosen.stream().map(name -> "\"" + name + "\"").toList()));
    }

    Path projectFolder(Map<String, Object> map) {
        return Path.of(String.valueOf(map.get("destFolder"))).toAbsolutePath().normalize()
                .resolve("jgen-ext-" + map.get("extensionName"));
    }
}
