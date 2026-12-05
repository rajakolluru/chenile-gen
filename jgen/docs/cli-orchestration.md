# CLI orchestration

`GenMain` is the Picocli entry point. It parses the options declared by the
`CliOptions` mixin and passes a fresh `CliContext` to `CliExecutor`.

The executor uses `XmlOrchConfigurator`, `OrchExecutorImpl` and the existing
`ProcessorFactory`. The flow is in
`jgen-cli/src/main/resources/org/chenile/jgen/cli/cli-processors.xml`;
its commands are in `org.chenile.jgen.cli.chain`.

## Routing and execution

`CliModeRouter` selects exactly one branch. The first matching option wins,
preserving the existing precedence:

1. `--completion`
2. `--search`
3. `--extensions`
4. `--list-blueprints`, then `-l` / `--list`
5. `--fetch`
6. `-r` / `--regenerate`
7. `-g` / `--generate-blueprint-file`
8. `-e` / `--emit-config`
9. Interactive or `-f` generation

The XML defines the sequence within each branch. Commands implement
`Command<CliContext>` and keep invocation state in the context. `CliChain`
uses OWIZ's `shouldStopChain` hook for the existing graceful exits when no
blueprints are installed or an input file does not specify a blueprint.
Exceptions propagate to Picocli's execution error handling.

## Responsibility boundaries

- Configuration selection, loading and emission share the named configuration
  rules in `CliConfigurations`. An explicitly supplied `-c` takes precedence over
  a configuration emitted with `-e`.
- Sample emission checks `-o` before emitting a configuration, then resolves the
  blueprint and calls `BlueprintSampleEmitter`. Companion content remains owned
  by each blueprint.
- Generation selects the blueprint, validates supplied inputs, collects visible
  fields in declaration order, executes the blueprint, and reports the result.
  `InputCapture`, `BlueprintInputService` and `BlueprintPayloadValidator` retain
  their existing input responsibilities.
- `ExecuteBlueprint` delegates to `BlueprintExecutor` in `jgen-base`. Its existing
  OWIZ chain owns rendering, hooks, child expansion, provenance and Git setup.
- Regeneration uses `Regenerator`, then writes and prints its comparison report.
  It loads a configuration override only when `-c` was supplied; otherwise the
  recorded configuration is used.
- Listing shares its installed and cached blueprint collection between human
  and shell completion formats. Search includes installed blueprints and catalogs.

The context creates its resolver only when a command needs it. It creates a
scanner only when prompting is necessary, and leaves process-owned standard
input open. File generation and informational modes do not read standard input.

## Verification

Run `mvn verify` from `jgen`. The CLI's existing tests cover configuration,
companion samples, discovery, validation and composition. Executable Cucumber
scenarios in `jgen-cli/src/test/resources/features/cli-orchestration.feature`
cover option precedence, validation before writes, file generation,
regeneration, interactive configuration selection and standard input ownership.
`CliOrchestrationTest` runs them through the module's JUnit Jupiter setup.
