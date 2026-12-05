package org.chenile.jgen.cli;

import java.io.File;
import picocli.CommandLine;

/** Picocli input contract, kept separate from invocation state. */
public class CliOptions {
    @CommandLine.Option(names = {"-c", "--config"}, paramLabel = "NAME",
            description = "Uses ~/.jgen/configs/NAME.json, or an absolute path (default: ~/.jgen/configs/default.json if it exists, else the bundled configuration)")
    public File configFile;
    @CommandLine.Option(names = {"-e", "--emit-config"}, paramLabel = "NAME",
            description = "Writes a copy of the bundled configuration to ~/.jgen/configs/NAME.json, or an absolute path; with -g, written first and used for the sample unless -c is given")
    public File configFileToEmit;
    @CommandLine.Option(names = {"-f", "--input-file"}, description = "Uses the input file instead of prompting")
    public File inputFile;
    @CommandLine.Option(names = {"-o", "--output-folder"}, paramLabel = "FOLDER",
            description = "Required with -g: the folder for input-file.json and any companion sample files")
    public File outputFolder;
    @CommandLine.Option(names = {"-g", "--generate-blueprint-file"}, description = "Writes a sample input file for the blueprint into the -o folder")
    public String generateBluePrint;
    @CommandLine.Option(names = {"-r", "--regenerate"}, description = "Regenerates a JGen-generated project with the current blueprint version into a separate folder and reports what changed")
    public File regenerateProject;
    @CommandLine.Option(names = {"--into"}, description = "With -r: the folder to regenerate into (default: <project>.regenerated next to the project)")
    public File regenerateInto;
    @CommandLine.Option(names = {"--blueprint"}, description = "With -r: regenerate with this blueprint instead, e.g. a newer github:owner/repo@version")
    public String regenerateWith;
    @CommandLine.Option(names = {"--fetch"}, description = "Fetches and caches a blueprint (github:owner/repo[@version]) and describes it")
    public String fetchBlueprint;
    @CommandLine.Option(names = {"--trust"}, description = "Trusts the blueprint sources used in this run without asking")
    public boolean trustAll;
    @CommandLine.Option(names = {"--offline"}, description = "Uses only installed and cached blueprints; never contacts GitHub")
    public boolean offline;
    @CommandLine.Option(names = {"--completion"}, paramLabel = "SHELL",
            description = "Prints the completion script for bash, zsh or fish, e.g. source <(jgen --completion bash)")
    public String completionShell;
    @CommandLine.Option(names = {"--search"}, arity = "0..1", fallbackValue = "", paramLabel = "TEXT",
            description = "Searches installed blueprints (name, description, category) and the catalogs (name, description, tag); lists everything without TEXT")
    public String searchText;
    @CommandLine.Option(names = {"--extensions"},
            description = "Lists the installed extensions: template engines, language packs (with their validation rules and helpers) and path tags")
    public boolean listExtensions;
    @CommandLine.Option(names = {"-l", "--list"},
            description = "Lists the installed blueprints, then those from cached catalogs and cached GitHub releases")
    public boolean listForPeople;
    @CommandLine.Option(names = {"--list-blueprints"}, hidden = true,
            description = "Lists installed and cached blueprints, one per line with a tab-separated description (used by completion)")
    public boolean listBlueprints;
}
