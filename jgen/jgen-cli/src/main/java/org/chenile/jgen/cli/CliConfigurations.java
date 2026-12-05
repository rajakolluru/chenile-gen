package org.chenile.jgen.cli;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.chenile.jgen.config.Config;
import org.chenile.jgen.config.ConfigProvider;
import org.chenile.jgen.remote.JgenSettings;
import org.chenile.jgen.util.CopyFromJar;
import static org.chenile.jgen.cli.InputCapture.captureOneOfMany;

/** Named configuration rules shared by CLI branches. */
public class CliConfigurations {
    public static final String DEFAULT_CONFIG_NAME = "default";
    private final ConfigProvider configProvider = new ConfigProvider();

    public void chooseConfig(CliContext context) throws IOException {
        Path folder = configsFolder();
        if (!Files.isDirectory(folder)) return;
        String defaultFile = DEFAULT_CONFIG_NAME + ".json";
        List<Path> others;
        try (var files = Files.list(folder)) {
            others = files.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".json")
                    && !p.getFileName().toString().equals(defaultFile)).sorted().toList();
        }
        if (others.isEmpty()) return;
        System.out.println("Configurations in " + folder + ":");
        List<String> names = new ArrayList<>();
        names.add(Files.isRegularFile(folder.resolve(defaultFile)) ? DEFAULT_CONFIG_NAME : DEFAULT_CONFIG_NAME + " (bundled)");
        others.forEach(p -> names.add(p.getFileName().toString().replaceFirst("\\.json$", "")));
        int c = captureOneOfMany(context.scanner(), names);
        if (c > 1) context.configFile = others.get(c - 2).toFile();
    }

    public Path emitConfigFile(File configFileToEmit) throws Exception {
        Path target = configPath(configFileToEmit);
        if (Files.exists(target))
            throw new IllegalArgumentException("The configuration " + target + " already exists; edit it, or choose another name");
        Files.createDirectories(target.getParent());
        new CopyFromJar().copyFromJar("config.json", target);
        System.out.println("Wrote the configuration " + target
                + (target.equals(configsFolder().resolve(DEFAULT_CONFIG_NAME + ".json")) ? " (used whenever -c is not given)" : ""));
        return target;
    }

    private Path configsFolder() {
        return JgenSettings.home().resolve("configs");
    }

    private Path configPath(File given) {
        String text = given.getPath();
        if (given.isAbsolute()) return given.toPath().normalize();
        if (text.isBlank() || text.contains("/") || text.contains(File.separator) || text.equals(".") || text.equals(".."))
            throw new IllegalArgumentException("Configuration \"" + text + "\" must be a name (stored in "
                    + configsFolder() + ") or an absolute path");
        return configsFolder().resolve(text.endsWith(".json") ? text : text + ".json");
    }

    public Config obtainConfig(File configFile) {
        if (configFile != null) {
            Path path = configPath(configFile);
            if (!Files.isRegularFile(path))
                throw new IllegalArgumentException("Missing configuration " + path + " (create it with: jgen -e "
                        + (path.startsWith(configsFolder()) ? path.getFileName().toString().replaceFirst("\\.json$", "") : path) + ")");
            System.out.println("Using the configuration " + path);
            return configProvider.obtainConfig(path.toFile());
        }
        Path defaultConfig = configsFolder().resolve(DEFAULT_CONFIG_NAME + ".json");
        if (Files.isRegularFile(defaultConfig)) {
            System.out.println("Using the configuration " + defaultConfig);
            return configProvider.obtainConfig(defaultConfig.toFile());
        }
        System.out.println("Using the bundled configuration (make your own default with: jgen -e default)");
        return configProvider.obtainDefaultConfig();
    }
}
