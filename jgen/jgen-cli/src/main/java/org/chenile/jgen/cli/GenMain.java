package org.chenile.jgen.cli;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;
import org.chenile.jgen.blueprints.BlueprintConfig;
import org.chenile.jgen.blueprints.BlueprintExecutor;
import org.chenile.jgen.blueprints.BlueprintInputService;
import org.chenile.jgen.blueprints.BlueprintPayloadValidator;
import org.chenile.jgen.blueprints.PayloadIssue;
import org.chenile.jgen.blueprints.PayloadValidation;
import org.chenile.jgen.blueprints.BlueprintSampleEmitter;
import org.chenile.jgen.blueprints.Registry;
import org.chenile.jgen.blueprints.model.FieldType;
import org.chenile.jgen.blueprints.model.InputField;
import org.chenile.jgen.config.Config;
import org.chenile.jgen.config.ConfigProvider;
import org.chenile.jgen.provenance.Regenerator;
import org.chenile.jgen.remote.BlueprintResolver;
import org.chenile.jgen.remote.TrustPrompt;
import org.chenile.jgen.util.CopyFromJar;
import picocli.CommandLine;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.chenile.jgen.cli.InputCapture.captureField;
import static org.chenile.jgen.cli.InputCapture.captureOneOfMany;

/**
 * Main method for the Java based Code Generator. It allows the user to identify the
 * blueprint and supply parameters to it. This triggers the blueprint generation.
 */
@CommandLine.Command(name = "jgen", mixinStandardHelpOptions = true,
        versionProvider = VersionProvider.class,
        description = "Java Based Blueprint Generator with support for plugins")
public class GenMain implements Runnable {
    /** The configuration used when -c is not given, if it exists in the configs folder. */
    public static final String DEFAULT_CONFIG_NAME = "default";
    private final ObjectMapper objectMapper = new ObjectMapper();
    ObjectWriter prettyWriter = objectMapper.writerWithDefaultPrettyPrinter();
    @CommandLine.Option(names = {"-c", "--config"}, paramLabel = "NAME",
            description = "Uses ~/.jgen/configs/NAME.json, or an absolute path (default: ~/.jgen/configs/default.json if it exists, else the bundled configuration)")
    private File configFile;
    @CommandLine.Option(names = {"-e", "--emit-config"}, paramLabel = "NAME",
            description = "Writes a copy of the bundled configuration to ~/.jgen/configs/NAME.json, or an absolute path; with -g, written first and used for the sample unless -c is given")
    private File configFileToEmit;
    @CommandLine.Option(names = {"-f", "--input-file"}, description = "Uses the input file instead of prompting")
    private File inputFile;
    @CommandLine.Option(names = {"-o", "--output-folder"}, paramLabel = "FOLDER",
            description = "Required with -g: the folder for input-file.json and any companion sample files")
    private File outputFolder;
    @CommandLine.Option(names = {"-g", "--generate-blueprint-file"}, description = "Writes a sample input file for the blueprint into the -o folder")
    private String generateBluePrint;
    @CommandLine.Option(names = {"-r", "--regenerate"}, description = "Regenerates a JGen-generated project with the current blueprint version into a separate folder and reports what changed")
    private File regenerateProject;
    @CommandLine.Option(names = {"--into"}, description = "With -r: the folder to regenerate into (default: <project>.regenerated next to the project)")
    private File regenerateInto;
    @CommandLine.Option(names = {"--blueprint"}, description = "With -r: regenerate with this blueprint instead, e.g. a newer github:owner/repo@version")
    private String regenerateWith;
    @CommandLine.Option(names = {"--fetch"}, description = "Fetches and caches a blueprint (github:owner/repo[@version]) and describes it")
    private String fetchBlueprint;
    @CommandLine.Option(names = {"--trust"}, description = "Trusts the blueprint sources used in this run without asking")
    private boolean trustAll;
    @CommandLine.Option(names = {"--offline"}, description = "Uses only installed and cached blueprints; never contacts GitHub")
    private boolean offline;
    @CommandLine.Option(names = {"--completion"}, paramLabel = "SHELL",
            description = "Prints the completion script for bash, zsh or fish, e.g. source <(jgen --completion bash)")
    private String completionShell;
    @CommandLine.Option(names = {"--search"}, arity = "0..1", fallbackValue = "", paramLabel = "TEXT",
            description = "Searches the blueprint catalogs by name, description or tag; lists everything without TEXT")
    private String searchText;
    @CommandLine.Option(names = {"--extensions"},
            description = "Lists the installed extensions: template engines, language packs (with their validation rules and helpers) and path tags")
    private boolean listExtensions;
    @CommandLine.Option(names = {"-l", "--list"},
            description = "Lists the installed blueprints, then those from cached catalogs and cached GitHub releases")
    private boolean listForPeople;
    @CommandLine.Option(names = {"--list-blueprints"}, hidden = true,
            description = "Lists installed and cached blueprints, one per line with a tab-separated description (used by completion)")
    private boolean listBlueprints;
    private BlueprintResolver resolver;
    private final BlueprintExecutor  blueprintExecutor = new BlueprintExecutor();
    private final BlueprintInputService blueprintInputService = new BlueprintInputService();
    private final ConfigProvider configProvider = new ConfigProvider();
    public static void main(String... args) {
        System.exit(new CommandLine(new GenMain()).execute(args));
    }
    @Override
    public void run() {
        try {
            if (completionShell != null){
                printCompletion();
                return;
            }
            if (searchText != null){
                search();
                return;
            }
            if (listExtensions){
                listExtensions();
                return;
            }
            if (listBlueprints){
                listBlueprints();
                return;
            }
            if (listForPeople){
                listForPeople();
                return;
            }
            if (fetchBlueprint != null){
                fetch();
                return;
            }
            if (regenerateProject != null){
                regenerate();
                return;
            }
            if (generateBluePrint != null){
                if (outputFolder == null)
                    throw new IllegalArgumentException("-g requires -o <folder> for the sample input");
                if (configFileToEmit != null) {
                    Path emitted = emitConfigFile();
                    if (configFile == null) configFile = emitted.toFile();
                }
                generateBluePrintFile();
                return;
            }
            if (configFileToEmit != null) {
                emitConfigFile();
                return;
            }
            try (Scanner scanner = new Scanner(System.in)) {
                if (inputFile == null && configFile == null) chooseConfig(scanner);
                blueprint(scanner);
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void regenerate() throws Exception {
        Path project = regenerateProject.toPath().toAbsolutePath().normalize();
        Path into = regenerateInto != null ? regenerateInto.toPath()
                : project.resolveSibling(project.getFileName() + ".regenerated");
        Config override = configFile != null ? obtainConfig() : null;
        Regenerator.RegenerationReport report = new Regenerator().regenerate(project, into, override, resolver(), regenerateWith);
        Path reportFile = Regenerator.writeReport(report);
        System.out.println("Regenerated " + report.previous().blueprint.name + " into " + report.regenerated());
        for (Regenerator.Change change : Regenerator.Change.values()) {
            var files = report.only(change);
            if (files.isEmpty()) continue;
            System.out.println(change + " (" + files.size() + ")");
            files.forEach(f -> System.out.println("  " + f.path()));
        }
        if (report.changes().isEmpty()) System.out.println("No differences: the project matches the current blueprint.");
        System.out.println("Report: " + reportFile);
        System.out.println("Compare with: git diff --no-index " + project + " " + report.regenerated());
    }

    private void generateBluePrintFile() throws Exception{
        Config config = obtainConfig();
        Map<String,Object> configMap = configProvider.getConfigAsMap(config);
        List<BlueprintConfig> list = List.copyOf(Registry.blueprints.values());
        if (list.isEmpty()){
            System.err.println("No blueprints found!");
            return;
        }
        BlueprintConfig blueprintConfig = resolver().resolve(generateBluePrint);
        Map<String,Object> expectedMap = new HashMap<>();
        expectedMap.put("blueprint",generateBluePrint);
        for(InputField inf: blueprintConfig.inputFields){
            expectedMap.put(inf.name, (inf.type == FieldType.RECORD_ARRAY || inf.type == FieldType.POM_Dependencies) ? List.of() : resolveDefaultValue(inf, configMap));
        }
        Path folder = outputFolder.toPath().toAbsolutePath().normalize();
        if (Files.exists(folder) && !Files.isDirectory(folder))
            throw new IllegalArgumentException("The -o destination must be a folder: " + folder);
        Files.createDirectories(folder);
        File destination = folder.resolve("input-file.json").toFile();
        BlueprintSampleEmitter.emit(blueprintConfig, destination.toPath(), expectedMap);

        String s = prettyWriter.writeValueAsString(expectedMap);
        try (FileWriter writer = new FileWriter(destination)) {
            writer.write(s);
            System.out.println("The file " + destination + " generated successfully with the inputs expected from blueprint " + generateBluePrint);
        } catch (IOException e) {
            throw new IOException("Cannot write blueprint input file: " + destination, e);
        }
    }

    /**
     * Offers the configurations in ~/.jgen/configs. The first choice is the default: default.json if it exists,
     * otherwise the bundled configuration. Asks nothing when there is no other configuration to choose.
     */
    private void chooseConfig(Scanner scanner) throws IOException {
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
        int c = captureOneOfMany(scanner, names);
        if (c > 1) configFile = others.get(c - 2).toFile();
    }

    /** Writes a copy of the bundled configuration where -e says, and returns that file. Never overwrites. */
    private Path emitConfigFile() throws Exception {
        Path target = configPath(configFileToEmit);
        if (Files.exists(target))
            throw new IllegalArgumentException("The configuration " + target + " already exists; edit it, or choose another name");
        Files.createDirectories(target.getParent());
        new CopyFromJar().copyFromJar("config.json", target);
        System.out.println("Wrote the configuration " + target
                + (target.equals(configsFolder().resolve(DEFAULT_CONFIG_NAME + ".json")) ? " (used whenever -c is not given)" : ""));
        return target;
    }

    /** ~/.jgen/configs: the one place where named configurations live. */
    private Path configsFolder() {
        return org.chenile.jgen.remote.JgenSettings.home().resolve("configs");
    }

    /**
     * Resolves the argument of -c or -e: an absolute path is used as given; a bare name (with or without .json)
     * means ~/.jgen/configs/NAME.json. Relative paths are refused so that configurations live in one place.
     */
    private Path configPath(File given) {
        String text = given.getPath();
        if (given.isAbsolute()) return given.toPath().normalize();
        if (text.isBlank() || text.contains("/") || text.contains(File.separator) || text.equals(".") || text.equals(".."))
            throw new IllegalArgumentException("Configuration \"" + text + "\" must be a name (stored in "
                    + configsFolder() + ") or an absolute path");
        return configsFolder().resolve(text.endsWith(".json") ? text : text + ".json");
    }

    private void blueprint(Scanner scanner) throws Exception {
        Config config = obtainConfig();
        Map<String,Object> configMap = configProvider.getConfigAsMap(config);
        List<BlueprintConfig> list = List.copyOf(Registry.blueprints.values());
        if (list.isEmpty()){
            System.err.println("No blueprints found!");
            return;
        }
        BlueprintConfig blueprintConfig;
        Map<String,Object> inputMap = null;
        if (inputFile == null)
            blueprintConfig = captureBlueprint(scanner,list);
        else {
            inputMap = readJson(inputFile);
            blueprintConfig = getBlueprintFromInput(inputMap,list);
            if (blueprintConfig == null) {
                System.err.println("No blueprints specified in the file. Quitting!");
                return;
            }
        }

        if (inputMap != null) checkInputFile(blueprintConfig, config, inputMap);
        Map<String,Object> map = new HashMap<>(configMap);
        buildInputMap(map,blueprintConfig,configMap,scanner,inputMap);
        blueprintExecutor.execute(blueprintConfig, config, map);
        System.out.println("Blue print " + blueprintConfig.name + " generated for inputs: ");
        System.out.println(map);
    }

    private Map<String,Object> readJson(File inputFile){
        try {
            return objectMapper.readValue(inputFile, Map.class);
        }catch(Exception e){
            throw new RuntimeException("Cannot read the input file " + inputFile + ": " + e.getMessage(), e);
        }
    }

    /**
     * Reports every problem in an input file at once, using the same validator as every other input path.
     * Warnings (undeclared or hidden keys) are printed; errors stop generation before anything is written.
     */
    private void checkInputFile(BlueprintConfig blueprintConfig, Config config, Map<String,Object> inputMap) {
        PayloadValidation validation = BlueprintPayloadValidator.validate(blueprintConfig, config, inputMap);
        for (PayloadIssue warning : validation.warnings())
            System.err.println("Warning: " + warning);
        if (validation.valid()) return;
        StringBuilder message = new StringBuilder("Input file " + inputFile + " has "
                + validation.errors().size() + " error(s) for blueprint " + blueprintConfig.name + ":");
        for (PayloadIssue error : validation.errors())
            message.append(System.lineSeparator()).append("  - ").append(error);
        throw new IllegalArgumentException(message.toString());
    }

    private BlueprintConfig getBlueprintFromInput(Map<String,Object> map, List<BlueprintConfig> list) throws IOException {
        Object name = map.get("blueprint");
        if (name == null || name.toString().isBlank()) return null;
        // A name, or a github: reference, which is fetched on first use.
        return resolver().resolve(name.toString());
    }

    private void printCompletion() throws IOException {
        String resource = switch (completionShell.toLowerCase()) {
            case "bash" -> "completion/jgen.bash";
            case "zsh" -> "completion/_jgen";
            case "fish" -> "completion/jgen.fish";
            default -> throw new IllegalArgumentException("--completion supports bash, zsh and fish, not " + completionShell);
        };
        try (var in = GenMain.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) throw new IOException("Missing " + resource + " in the jgen jar");
            System.out.print(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    /** Prints every installed extension, built in or added, grouped by kind. */
    private void listExtensions() {
        var all = org.chenile.jgen.ext.Extensions.all();
        System.out.println("Template engines:");
        for (var engine : org.chenile.jgen.ext.Extensions.engines())
            System.out.println("  " + describe(all.get(engine.name())) + "  *" + engine.extension());
        System.out.println("Language packs:");
        for (var pack : org.chenile.jgen.ext.Extensions.packs()) {
            System.out.println("  " + describe(all.get(pack.name())));
            for (var rule : pack.rules()) System.out.println("      " + rule.name() + "  " + rule.description());
            for (var helper : new java.util.TreeSet<>(pack.helpers().keySet())) System.out.println("      helper " + helper);
        }
        System.out.println("Path tags (in the order they run):");
        for (var tag : org.chenile.jgen.ext.Extensions.tags())
            System.out.println("  " + describe(all.get(tag.name())) + "  order " + tag.order());
        System.out.println("Template helpers: " + String.join(", ",
                new java.util.TreeSet<>(org.chenile.jgen.ext.Extensions.helpers().keySet())));
    }

    private static String describe(org.chenile.jgen.ext.Extensions.Entry entry) {
        String version = entry.version();
        return entry.name() + (version == null ? "" : " " + version) + (entry.builtIn() ? " (built in)"
                : " (" + entry.implementation().getClass().getName() + ")");
    }

    /** Installed blueprints, then cached github: references, as "name<TAB>description" lines (used by completion). */
    private void listBlueprints() throws IOException {
        for (var rows : blueprintsBySource().values())
            for (var row : rows) System.out.println(row[0] + "\t" + row[1]);
    }

    /** The same blueprints as {@link #listBlueprints()}, grouped by where they come from, in aligned columns. */
    private void listForPeople() throws IOException {
        var sections = blueprintsBySource();
        int width = sections.values().stream().flatMap(List::stream).mapToInt(row -> row[0].length()).max().orElse(10);
        for (var section : sections.entrySet()) {
            if (section.getValue().isEmpty()) continue;
            System.out.println(section.getKey() + ":");
            for (var row : section.getValue()) System.out.printf("  %-" + width + "s  %s%n", row[0], row[1]);
            System.out.println();
        }
        System.out.println("Use one with: jgen -g <name> -o <folder>   (find more with: jgen --search [text])");
    }

    /**
     * Name and description of every blueprint jgen can use without contacting GitHub, by source:
     * installed, from cached catalogs, and cached github: releases. Never fails on a bad catalog cache.
     */
    private Map<String, List<String[]>> blueprintsBySource() throws IOException {
        Map<String, List<String[]>> sections = new LinkedHashMap<>();
        List<String[]> installed = new ArrayList<>();
        Registry.blueprints.values().stream()
                .sorted(Comparator.comparing((BlueprintConfig b) -> b.name))
                .forEach(b -> installed.add(new String[]{b.name, oneLine(b.description)}));
        sections.put("Installed blueprints", installed);
        List<String[]> fromCatalogs = new ArrayList<>();
        try {
            for (var catalog : resolver().catalogs().cachedOnly())
                for (var entry : catalog.catalog().blueprints.entrySet())
                    fromCatalogs.add(new String[]{entry.getKey(), oneLine(entry.getValue().description)
                            + " (catalog " + catalog.alias() + ")"});
        } catch (IOException ignored) {
            // listing must never fail
        }
        sections.put("From cached catalogs", fromCatalogs);
        List<String[]> cachedReleases = new ArrayList<>();
        sections.put("Cached GitHub releases", cachedReleases);
        Path cache = org.chenile.jgen.remote.JgenSettings.home().resolve("cache").resolve("github");
        if (!Files.isDirectory(cache)) return sections;
        try (var versions = Files.find(cache, 3, (p, a) -> a.isDirectory() && cache.relativize(p).getNameCount() == 3)) {
            versions.map(cache::relativize).sorted()
                    .forEach(p -> cachedReleases.add(new String[]{"github:" + p.getName(0) + "/" + p.getName(1)
                            + "@" + p.getName(2), "cached release"}));
        }
        return sections;
    }

    /**
     * Installed blueprints whose name, description or category contain the text, then catalog entries whose name,
     * description or tags do; everything for blank text. Says plainly when catalogs are unreadable or empty.
     */
    private void search() throws IOException {
        String needle = searchText.toLowerCase(Locale.ROOT).trim();
        List<String[]> rows = new ArrayList<>();
        Registry.blueprints.values().stream()
                .filter(b -> needle.isEmpty() || (b.name + " " + Objects.toString(b.description, "") + " "
                        + Objects.toString(b.category, "")).toLowerCase(Locale.ROOT).contains(needle))
                .sorted(Comparator.comparing((BlueprintConfig b) -> b.name))
                .forEach(b -> rows.add(new String[]{"installed/" + b.name, oneLine(b.description),
                        b.category == null || b.category.isBlank() ? "" : "[" + b.category + "]"}));
        var catalogs = resolver().catalogs();
        var loaded = catalogs.all();
        for (var match : catalogs.search(searchText))
            rows.add(new String[]{match.catalog().alias() + "/" + match.name(), oneLine(match.entry().description),
                    match.entry().source + (match.entry().tags.isEmpty() ? "" : "  [" + String.join(", ", match.entry().tags) + "]")});
        List<String> searched = new ArrayList<>(List.of("installed"));
        loaded.forEach(catalog -> searched.add(catalog.alias()));

        if (rows.isEmpty()) {
            System.out.println(needle.isEmpty() ? "No blueprints are installed, and no catalog lists any."
                    : "No installed blueprint or catalog entry matches \"" + searchText.trim() + "\" (searched: "
                    + String.join(", ", searched) + ").");
        } else {
            int width = rows.stream().mapToInt(row -> row[0].length()).max().orElse(10);
            for (var row : rows) {
                System.out.printf("%-" + width + "s  %s%n", row[0], row[1]);
                if (!row[2].isEmpty()) System.out.printf("%-" + width + "s  %s%n", "", row[2]);
            }
        }
        System.out.println();
        if (loaded.isEmpty())
            System.out.println("No catalog could be read" + (offline ? " (offline, and none is cached)" : "")
                    + "; only installed blueprints were searched.");
        else if (loaded.stream().allMatch(catalog -> catalog.catalog().blueprints.isEmpty()))
            System.out.println("The catalogs " + searched.subList(1, searched.size()) + " list no blueprints yet.");
        if (!rows.isEmpty())
            System.out.println("Use one with: jgen -g <name> -o <folder>   (catalog entries also as <catalog>/<name> or <name>@<version>)");
    }

    private static String oneLine(String text) {
        return text == null ? "" : text.replaceAll("\\s+", " ").trim();
    }

    private BlueprintResolver resolver() {
        if (resolver == null) resolver = BlueprintResolver.defaults(consolePrompt(), offline, trustAll);
        return resolver;
    }

    private static TrustPrompt consolePrompt() {
        return reference -> {
            java.io.Console console = System.console();
            if (console == null) return TrustPrompt.Decision.DENY;
            String answer = console.readLine("%ngithub:%s is not a trusted blueprint source. Blueprints run Java code on "
                    + "your machine.%nTrust it? [y] this time, [a]lways, [N]o: ", reference.repository());
            if (answer == null) return TrustPrompt.Decision.DENY;
            return switch (answer.trim().toLowerCase()) {
                case "y", "yes" -> TrustPrompt.Decision.ALLOW_ONCE;
                case "a", "always" -> TrustPrompt.Decision.ALLOW_ALWAYS;
                default -> TrustPrompt.Decision.DENY;
            };
        };
    }

    private void fetch() throws Exception {
        BlueprintConfig blueprint = resolver().resolve(fetchBlueprint);
        System.out.println("Blueprint   " + blueprint.name + (blueprint.version == null ? "" : " " + blueprint.version));
        if (blueprint.description != null) System.out.println("            " + blueprint.description);
        if (blueprint.fetchedFrom != null) System.out.println("Source      " + blueprint.fetchedFrom);
        if (blueprint.sha256 != null) System.out.println("SHA-256     " + blueprint.sha256);
        System.out.println("Use it with: jgen -g " + (blueprint.fetchedFrom != null ? blueprint.fetchedFrom : blueprint.name)
                + " -o <folder>");
    }

    private BlueprintConfig captureBlueprint(Scanner scanner,List<BlueprintConfig> list){
        List<String> sList = list.stream().map(bp -> bp.description + " (" + bp.name + ")").toList();
        System.out.println("Registered Blueprints:");
        int c = captureOneOfMany(scanner,sList);
        return list.get(c-1);
    }

    /** The -c configuration, else ~/.jgen/configs/default.json if it exists, else the bundled one. */
    private Config obtainConfig(){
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

    static String resolveDefaultValue(InputField field, Map<String,Object> configMap){
        if (field.defaultValue == null || field.defaultValue.isEmpty()) {
            return null;
        }
        if (configMap == null || configMap.isEmpty()) {
            return field.defaultValue;
        }
        // Sample inputs may still reference fields the user has not supplied.
        // Validate only when those inputs are captured for actual generation.
        return new org.apache.commons.text.StringSubstitutor(configMap).replace(field.defaultValue);
    }

    static Object normalizeFieldValue(InputField field, Object value) {
        if (field.type != FieldType.BOOLEAN) {
            return value;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        return "y".equalsIgnoreCase(value.toString()) || "true".equalsIgnoreCase(value.toString());
    }

    private void buildInputMap(Map<String,Object> map,BlueprintConfig blueprintConfig,
                               Map<String,Object> configMap,Scanner scanner,
                               Map<String,Object> inputMap){

        for(InputField field: blueprintConfig.inputFields){
            if (!blueprintInputService.isVisible(field, map)) continue;
            Object value = captureField(field,map,scanner,inputMap);
            map.put(field.name, normalizeFieldValue(field, value));
        }
    }

}
