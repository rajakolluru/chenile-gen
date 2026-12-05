# JGen

JGen is a Java-based code generator for the Chenile ecosystem. It packages a shared generation engine, a CLI, and a set of blueprint modules that generate different kinds of Chenile projects.

At a high level:

1. The CLI loads blueprint plugins from the classpath.
2. The user selects a blueprint and provides inputs.
3. The generation engine copies that blueprint's template tree into an output folder.
4. The engine renders templates, renames placeholder paths, applies conditional folders, and runs any blueprint-specific hooks.

## Repository Structure

- `jgen-base`: core generation engine, blueprint model, config loading, and file-processing pipeline.
- `jgen-cli`: command-line entrypoint and interactive/non-interactive input capture.
- `bp-*`: blueprint plugins. Each plugin contributes:
  - `META-INF/blueprint.json` to declare the blueprint
  - an optional `Init...Blueprint` hook
  - a template folder under `src/main/resources`

## Available Blueprints

The repository currently packages these built-in blueprints:

- `chenile-service`: generates a Chenile service
- `chenile-headless-service`: generates a non-HTTP Chenile service
- `chenile-ecosystem`: composes service, mini-monolith, registry, cconfig, headless-service, and query blueprints
- `wfservice`: generates a workflow service
- `wfcustom`: generates a custom workflow service from a workflow XML file
- `chenile-interceptor`: generates a Chenile interceptor
- `batch`: generates a batch process from a batch definition JSON file
- `chenile-process-worker-set`: expands a complete prepared process definition set
- `chenile-process-workers`: generates one definition's executor or splitter/aggregator JAR
- `chenile-process-management`: generates a process server and worker mini-monoliths, per-definition worker JARs and an optional registry host ([guide](bp-process-management/README.md))
- `it`: generates an integration test project
- `minimonolith`: generates a mini monolith
- `mybatisQuery`: generates a MyBatis query module
- `jgen-blueprint`: generates a new JGen blueprint, as a self-contained project or a module of this build
- `jgen-extension`: generates a new JGen extension jar (path tag, language pack or template engine) that exposes no blueprint

These names are the values used with `-g` and in input JSON files under the `blueprint` field.

## Declarative Input Validation

Input fields can declare a `validation` rule such as `JAVA_IDENTIFIER`,
`JAVA_PACKAGE`, or `HTTP_URL`. JGen applies it across CLI, portal, and composed
blueprint inputs before generation. See [input validation](docs/input-validation.md)
for the supported rules and nested-field examples.

## Composable Blueprints

All built-in blueprints accept an optional `super_pom` (`SuperPOM`) and additional
`dependencies` (`POM_Dependencies`). Each blueprint selects the destination POM;
custom blueprints may declare multiple independently named dependency fields.
Existing inputs and default parents remain supported. See the
[composition contract and examples](docs/composable-blueprints.md).

## Aggregated Blueprints

A template folder such as `%{{minimonolith role=worker}}` invokes another
registered blueprint. The enclosing blueprint registers `childBlueprintInputs`
to compute that child's inputs from its current map, the blueprint name, and
string attributes. Repeated and nested invocations are supported. See
[aggregated blueprints](docs/aggregated-blueprints.md) for syntax, lifecycle,
callback examples, and output placement.

## Build

Build the full multi-module Maven project:

```bash
make all
```

This builds the modules and prepares the CLI wrapper script under `jgen-cli/bin/`.

## CLI Overview

The CLI entrypoint is `jgen`. `GenMain` is only the Picocli entry point: it parses the `CliOptions` mixin and runs
an OWIZ flow, `jgen-cli/src/main/resources/org/chenile/jgen/cli/cli-processors.xml`. A router picks one mode chain
from the options, and each chain is made of small commands in `org.chenile.jgen.cli.chain` that share a
per-invocation `CliContext`. See [CLI orchestration](docs/cli-orchestration.md).

It supports three main workflows:

- interactive generation
- generation from an input JSON file
- utility commands to emit config and sample blueprint input files

The helper launcher script is:

```bash
jgen-cli/bin/jgen.sh
```

It finds the latest built `jgen-cli-*.jar` in `target/` and runs it with `java -jar`.

Internally, the CLI does very little generation work itself. Its responsibility is to:

1. load config
2. discover blueprints
3. collect and validate user input
4. hand the selected blueprint and input map to the shared executor in `jgen-base`

## CLI Options

- `-c, --config <name>`: use `~/.jgen/configs/<name>.json`, or an absolute path (default: `~/.jgen/configs/default.json` if it exists, else the bundled config)
- `-e, --emit-config <name>`: copy the bundled config to `~/.jgen/configs/<name>.json`, or an absolute path; never overwrites; with `-g`, it is written first and used for the sample
- `-f, --input-file`: read blueprint inputs from a JSON file
- `-g, --generate-blueprint-file`: generate a sample input JSON for a specific blueprint (needs `-o`)
- `-o, --output-folder <folder>`: required with `-g`; receives `input-file.json` and any companion sample files
- `-l, --list`: list installed blueprints, then those from cached catalogs and cached GitHub releases
- `--search [text]`: search installed blueprints (name, description, category) and the catalogs (name, description, tags); everything without text

## Interactive Flow

Running `jgen` without `-f` starts interactive mode.

The flow is:

1. If `~/.jgen/configs/` holds configurations other than `default.json`, the CLI offers them as choices (unless `-c` is given).
2. It loads all registered blueprints from the classpath.
3. It displays the available blueprints as a menu.
4. It prompts for each declared input field.
5. It executes the selected blueprint through the shared generation pipeline.

Input prompting and validation are implemented in `jgen-cli/src/main/java/org/chenile/jgen/cli/InputCapture.java`.

Defaults such as `${defaultVersion}` are resolved against the chosen config. Boolean fields accept `y` or `n`. File fields must point to existing files.

If the user presses enter on a prompt, the default value is used when one exists. If the field has no default, input is required before execution can continue.

## Non-Interactive Flow

Running with `-f <input.json>` skips prompting and reads inputs from JSON.

The input file must include:

```json
{
  "blueprint": "chenile-api"
}
```

along with any other fields required by that blueprint.

The CLI uses the `blueprint` value to select the blueprint definition, fills any missing values from defaults, validates the result, and then runs generation.

A typical non-interactive input file for `chenile-service` looks like this:

```json
{
  "blueprint": "chenile-api",
  "service": "orders",
  "serviceVersion": "0.0.1-SNAPSHOT",
  "destFolder": "./output",
  "security": "n",
  "jpa": "y",
  "cloudSwitchEnabled": "n"
}
```

Boolean values are expected in the CLI's own `y` and `n` format at input time. During processing, enabled booleans are normalized into the template map as `"true"`.

### Headless Chenile Services

`chenile-headless-service` creates a Spring-managed Chenile controller without
`@RestController` or a `chenile-http` dependency. Its generated controller uses
`@ChenileOperation` and `@ChenileBody`, so it can be invoked by Chenile's core
runtime or receive events without an HTTP endpoint.

The `registerInServiceRegistry` prompt controls the generated
`@ChenileController(registerInServiceRegistry = ...)` value. It defaults to
`y`; choose `n` for ephemeral, event-only, or serverless services that should
remain in the local Chenile configuration but must not be published to the
remote service registry.

### Complete Chenile Ecosystems

`chenile-ecosystem` composes the established JGen blueprints rather than
maintaining a second set of project templates. It always generates an HTTP
`chenile-service` and the primary `minimonolith` that packages it. Its prompts
then allow the following additions:

- a separate service-registry mini monolith and registry delegates in the
  generated application mini monoliths;
- cconfig in the primary mini monolith;
- a `chenile-headless-service` and a dedicated mini monolith that packages it;
- a `mybatisQuery` service and a mini monolith with the query controller.

For non-interactive use, first emit the current input contract, then edit it:

```bash
jgen-cli/bin/jgen.sh -g chenile-ecosystem -o ecosystem-input
jgen-cli/bin/jgen.sh -f ecosystem-input/input-file.json
```

Use `y` or `n` for the option fields in an input JSON file. When service
registry support is selected, `serviceRegistryUrl` identifies the generated
registry endpoint. JGen creates one `<ecosystem>` folder under `destFolder`.
Its `pom.xml` is the Maven reactor parent for every generated project, so run
`mvn install` from that folder to build the ecosystem. Each generated project
also has its own README. Set distinct server ports before starting multiple
mini monoliths together.

## Generating a Sample Input File

The `-g` option emits a sample JSON file for a named blueprint based on that blueprint's declared input fields.
`-o` is required: it names the folder that receives `input-file.json`.

Example:

```bash
jgen-cli/bin/jgen.sh -g chenile-api -o api-input
```

That file can then be edited and used for non-interactive generation:

```bash
jgen-cli/bin/jgen.sh -f api-input/input-file.json
```

This is the safest way to learn a blueprint because the generated JSON shows exactly which fields the blueprint expects.

### Companion samples for file inputs

Blueprints that take file inputs also write their own sample files into the `-o` folder, next to the main
input JSON:

```bash
jgen-cli/bin/jgen.sh -g chenile-process-management -o process-specs
jgen-cli/bin/jgen.sh -g wfcustom -o workflow-specs
```

The first command creates `process-specs/input-file.json`,
`process-specs/input-file-processSpec.json` and
`process-specs/input-file-scheduleSpec.json`; the second creates
`workflow-specs/input-file.json` and `workflow-specs/input-file-xmlFile.xml`.

The main input JSON contains paths to these companions. Fill in required
project/service names and customize the samples, then run
`jgen -f process-specs/input-file.json`. Emission never runs project-generation
hooks and refuses to overwrite existing main or companion files.

Blueprint authors register `SampleInputFile` emitters in
`BlueprintConfig.sampleInputFiles`, keyed by their FILE input name. The emitter
owns the content; the framework only assigns
`<output-stem>-<input-field><extension>`, invokes the emitter and fills the input
reference. Packaged JSON/XML resources can use `SampleInputFile.resource(...)`;
custom emitters can write their own sample data without CLI changes.

### Configuration and sample together

`-e` can be combined with `-g`. JGen writes the configuration first and builds the sample from it, unless `-c`
names another configuration:

```bash
jgen-cli/bin/jgen.sh -e acme -g chenile-service -o orders
# edit ~/.jgen/configs/acme.json and orders/input-file.json
jgen-cli/bin/jgen.sh -c acme -f orders/input-file.json
```

## Configuration

Configurations live in one place, `~/.jgen/configs/` (under `$JGEN_HOME_DIR` if set), so they work from any
folder. `-c` and `-e` take a name, meaning `~/.jgen/configs/<name>.json` (`.json` is optional), or an absolute
path. Relative paths such as `./acme.json` are refused.

```bash
jgen -e default        # ~/.jgen/configs/default.json: used whenever -c is not given
jgen -e acme           # ~/.jgen/configs/acme.json
jgen -c acme -f orders/input-file.json
jgen -c /work/team/jgen.json -f orders/input-file.json
```

`default` is special: when it exists, every run without `-c` uses it. Without it, JGen uses the bundled config.
`-e` never overwrites an existing configuration. JGen prints which configuration each run uses.

The bundled config is packaged in:

`jgen-base/src/main/resources/config.json`

It provides values such as:

- package segments: `com`, `company`, `org`
- Chenile versions
- default service name
- default version
- default destination folder

These config values are merged into the runtime input map before template rendering, so templates can reference both blueprint inputs and global defaults.

For example, a blueprint field may declare:

```json
{
  "name": "destFolder",
  "defaultValue": "${defaultDestFolder}"
}
```

At runtime, that placeholder is resolved from the selected config file before prompting or validation.

## Blueprint Runtime Compatibility

Blueprints can declare the minimum Chenile runtime they need with the optional
`sinceVersion` property. Use it when a blueprint generates code that relies on
an API, annotation, configuration option, or behavior introduced in a specific
Chenile release.

```json
{
  "name": "chenile-headless-service",
  "description": "Generates a non-HTTP Chenile service",
  "sinceVersion": "2.1.31",
  "templateFolder": "headless-service-template"
}
```

The selected JGen config supplies the installed-runtime target through
`chenileVersion`:

```json
{
  "chenilePackage": "org.chenile",
  "chenileVersion": "2.1.31"
}
```

During generation, JGen compares these values using Maven version ordering.
Generation proceeds when the config version is equal to or newer than
`sinceVersion`. A blueprint with no `sinceVersion` remains compatible with any
config version.

| Blueprint `sinceVersion` | Config `chenileVersion` | Result |
| --- | --- | --- |
| omitted | `2.1.8` | generation proceeds |
| `2.1.31` | `2.1.8` | rejected |
| `2.1.31` | `2.1.31` | generation proceeds |
| `2.1.31` | `2.2.0` | generation proceeds |

For example, this command rejects a headless-service blueprint when
`~/.jgen/configs/chenile-2.1.8.json` declares `"chenileVersion": "2.1.8"`:

```bash
jgen-cli/bin/jgen.sh -c chenile-2.1.8 -f headless-service-input.json
```

The error identifies the blueprint, required version, and configured version:

```text
Blueprint 'chenile-headless-service' requires Chenile version 2.1.31 or later,
but the selected config declares 2.1.8.
```

The check is an OWIZ processor named `version-validator`. It runs after JGen
has resolved the selected config and before blueprint hooks, template copying,
or generated-file changes. The portal uses the same execution chain; an
incompatible portal generation finishes as a failed operation without creating
the blueprint output.

`jgen.sh -g` only emits a sample input file and does not execute the generation
chain. Compatibility is enforced when that input file is subsequently run with
`jgen.sh -f`.

### Choosing `sinceVersion` as a Blueprint Author

Set `sinceVersion` to the first Chenile version that supplies every framework
feature the template uses—not necessarily the current JGen version. Keep it
omitted when the template has no release-specific dependency. When a template
starts using a newer Chenile API, raise `sinceVersion` in the same change and
test generation against both the minimum accepted config and the immediately
older rejected config.

## How Blueprints Plug In

Blueprint discovery is handled by the registry in `jgen-base`. It scans the classpath for every `META-INF/blueprint.json`, deserializes each file into a blueprint definition, and invokes the blueprint's optional init hook.

Each blueprint declares:

- `name`
- `description`
- optional `sinceVersion`, the minimum supported `chenileVersion` in the selected config
- `templateFolder`
- `inputFields`
- an optional `initHook`

Some blueprints only derive additional template variables such as capitalized names. Others do more advanced work, such as reading workflow XML or batch JSON and injecting derived structures into the template map before generation.

A typical blueprint module looks like this:

```text
bp-something/
  src/main/java/.../InitSomethingBlueprint.java
  src/main/resources/META-INF/blueprint.json
  src/main/resources/something-template/...
```

The JSON file is declarative. It defines the blueprint's public contract. The Java init hook is imperative. It adds any computed values that the templates need.

Hooks can also be JavaScript: `"scripts": {"postInputCapture": "scripts/hooks.js"}` in `blueprint.json` names a file with a `postInputCapture(inputs, jgen)` function. Scripts run in a GraalJS sandbox (no Java, network, processes or files outside the generated project) and need no build, so the blueprint stays template-only. See `org.chenile.jgen.script.ScriptHooks` and https://jgen.chenile.org/scripting/.

When a blueprint sets `sinceVersion`, JGen compares it with the selected
configuration's `chenileVersion` using Maven version ordering before it emits
any files. Generation is rejected when the selected version is older or absent.
For example, a blueprint declaring `"sinceVersion": "2.1.31"` cannot run
against a config declaring `"chenileVersion": "2.1.8"`.

Examples of blueprint-specific hook behavior in this repository:

- `bp-service`, `bp-wfservice`, and similar modules derive capitalized names like `Service`
- `bp-wfcustom` parses a workflow XML file and injects workflow/testcase data into the template map
- `bp-batch` parses a batch definition file and computes root and child process metadata before generation

## Workflow Blueprint Notes

The workflow blueprints `bp-wfservice` and `bp-wfcustom` now generate two Chenile service layers around the same STM wiring:

- the primary workflow mutation service, backed by `_serviceStateEntityService_`
- a runtime workflow introspection service, backed by `_serviceStateEntityInfoService_`

The generated configuration instantiates `StateEntityInfoServiceImpl` from the same `STMFlowStoreImpl` and `STMActionsInfoProvider` used by the main workflow service.

The generated controller layer also includes a per-service `StateEntityInfoController` under the service's `configuration.controller` package. It exposes admin-style endpoints under `/{service}/info/...` for:

- state diagram rendering
- allowed action lookup
- workflow JSON rendering
- generated testcase output
- testcase visualization
- testcase state-diagram rendering

This controller is generated per service instead of being shared globally so that the Chenile `serviceName` remains service-qualified, matching the rest of the workflow blueprint naming convention.
The state-diagram endpoints return PNG bytes in the payload, which allows admin UIs to render workflow visuals directly without a second PlantUML conversion step.

## Generation Pipeline

The shared execution pipeline lives in:

`jgen-base/src/main/resources/org/chenile/jgen/template/processors.xml`

The pipeline performs these steps:

1. merge config defaults into the input map
2. validate the blueprint's optional `sinceVersion`
3. run blueprint pre-generation hooks
4. copy the template folder into the destination
5. load helper lambdas for templates
6. render `.mustache` files
7. expand `.filelist` outputs into multiple files
8. replace placeholders in file and folder names such as `__service__`
9. turn `_DoT_` in file and folder names into a dot (`_DoT_gitignore` becomes `.gitignore`)
10. process conditional folders such as `%%jpa=true%%`
11. expand included blueprint markers through their own generation pipelines
12. run blueprint post-processing hooks
13. write the generation record (`.jgen/generation.json`)
14. with `initGit` true, make the project a local Git repository (and add the blueprint's `gitRepositoryField`
    value as `origin`)
15. run the blueprint's final hook

Steps 7–10 are path tags (`org.chenile.jgen.template.tags`): `filelist`, `placeholder`, `dot` and `conditional`,
applied in order by the single `path-tag-processor` step. Extension jars can add tags through
`META-INF/services/org.chenile.jgen.template.tags.PathTag`; the generation record lists them, and `jgen -r`
refuses to regenerate without them.

Path tags are one of three extension points in `org.chenile.jgen.ext.Extensions`, with template engines
(`TemplateEngine`, picked by file extension: Mustache built in, Pebble `.peb` in `jgen-ext-pebble`) and language
packs (`LanguagePack`: validation rules such as `PYTHON_MODULE` or `NPM_PACKAGE`, and template helpers). A blueprint
declares the extensions it needs with `"requires": ["pebble", "python"]`. `jgen --extensions` lists what is
installed. See https://jgen.chenile.org/extensions/.

The execution path in code is:

1. the CLI flow (`cli-processors.xml`; the `generate` chain's `CollectInputs`) prepares the `Map<String,Object>` input map
2. `BlueprintExecutor` wraps that map in a `TemplateContext`
3. the orchestration engine runs the processors listed in `processors.xml`
4. each processor mutates the output tree or the context

This means the overall behavior is intentionally data-driven. The CLI does selection and validation, while the processor chain performs the file generation work.

## Template Conventions

The template folders under each `bp-*` module are the most important part of the repository. Several naming conventions are used throughout the templates.

### 1. Mustache files

Files ending in `.mustache` are rendered with Mustache and then written without the suffix.

Example:

- template file: `__Service__Application.java.mustache`
- generated file: `OrdersApplication.java`

### 2. Placeholder names in file and folder paths

File and directory names can contain placeholders of the form `__name__`.

Example:

- template folder: `__service__/__service__-service`
- generated folder for service `orders`: `orders/orders-service`

These replacements happen after file contents are rendered.

### 3. Dots in names: `_DoT_` (2.5.1)

Every `_DoT_` in a file or folder name becomes a dot. Use it for dotfiles and dot-folders, which Maven leaves out
of a blueprint jar and Git treats specially:

- `_DoT_gitignore` becomes `.gitignore`
- `_DoT_github/workflows/release.yml` becomes `.github/workflows/release.yml`
- `__service___DoT_properties` becomes `orders.properties` (placeholders are replaced first)

### 4. Conditional folders

Folders named like `%%key=value%%` are conditional.

Example:

- `%%jpa=true%%`

If the input map contains `jpa=true`, the contents of that folder are moved into the parent directory. Otherwise the folder is discarded.

This is how one blueprint can package alternative file trees for optional features such as JPA or security.

### 5. File lists

Files ending in `.filelist` are synthetic multi-file containers. After rendering, they are split into separate files.

The internal format is:

```text
--START--abc.txt
contents of abc.txt
--END--
--START--xyz.txt
contents of xyz.txt
--END--
```

This is useful when a template needs to generate a variable number of related files from one source template.

## Worked Example

Suppose you want to generate a Chenile service named `orders`.

1. Build the project:

```bash
make all
```

2. Generate a sample input file:

```bash
jgen-cli/bin/jgen.sh -g chenile-api -o orders
```

3. Edit `orders/input-file.json`:

```json
{
  "blueprint": "chenile-api",
  "service": "orders",
  "serviceVersion": "0.0.1-SNAPSHOT",
  "destFolder": "./output",
  "security": "n",
  "jpa": "y",
  "cloudSwitchEnabled": "n"
}
```

4. Run generation:

```bash
jgen-cli/bin/jgen.sh -f orders/input-file.json
```

What happens next:

1. the service blueprint is selected from the registry
2. its init hook derives `Service=Orders`
3. the `service-template` tree is copied into `./output`
4. `.mustache` files are rendered using the input/config map
5. path placeholders such as `__service__` and `__Service__` are renamed
6. conditional folders such as `%%jpa=true%%` are applied
7. the output becomes a ready-to-build generated service project

## Creating an Extension With `jgen-extension`

`jgen-extension` generates `jgen-ext-<extensionName>/`, a jar of [extensions](https://jgen.chenile.org/extensions/)
that exposes no blueprint (no `bp-` prefix, no `META-INF/blueprint.json` in `src/main`). It asks the same layout
questions as `jgen-blueprint` (`buildInJgen`, then `standaloneRepo`, `groupId`, `extensionVersion`), and which
extensions to include; at least one is required:

| Input | Default | Class | What it does |
|---|---|---|---|
| `pathTag` | `y` | `<ExtensionName>KebabTag` (tag `<name>-kebab`, order 250) | `++key++` in a file or folder name becomes the kebab-case input value |
| `languagePack` | `n` | `<ExtensionName>Pack` (pack `<name>`) | rule `<NAME>_LABEL` and helper `<name>Label` |
| `templateEngine` | `n` | `<ExtensionName>TemplateEngine` (engine `<name>-subst`) | renders `*.<name>` files, replacing `${key}` and `${key\|helper}` |

Each class is in `<com>.<company>.<org>.<extensionName>` and listed in its `META-INF/services` file. The tests use a
sample blueprint, `<extensionName>-sample`, that lives only in `src/test/resources`: it names the extensions in
`requires` and its templates use them, so `mvn test` exercises the extensions the way JGen does while the jar ships
only the extensions.

```bash
jgen -g jgen-extension -o kebab            # pathTag is y by default: just the kebab-case path tag
# set extensionName in kebab/input-file.json
jgen -f kebab/input-file.json
cd output/jgen-ext-<extensionName> && mvn package
cp target/jgen-ext-*.jar ~/.jgen/blueprints/ && jgen --extensions
```

Names come from the extension name, because extension, rule and helper names are global. `InitJGenExtension`
derives them. Extensions are discovered only from jars in a blueprints folder (`~/.jgen/blueprints`,
`JGEN_BLUEPRINTS`), not from blueprints fetched with `jgen -g github:…`.

## Creating a New Blueprint With `jgen-blueprint`

The repository includes a blueprint named `jgen-blueprint` whose job is to generate the skeleton of a new blueprint.

It does not generate a complete blueprint implementation. It generates the project shell that you then finish.
Its first question decides where the blueprint will be built:

| `buildInJgen` | What you get |
|---|---|
| `n` (default) | A self-contained Maven project that builds anywhere. Its groupId defaults to `com.company.org` from the JGen configuration (override it with `groupId`); its version is `blueprintVersion`; it depends on `org.chenile.jgen:jgen-base` (the generating JGen's version) as `provided`. With `standaloneRepo` set to `y` it also gets a README, a release workflow and a local Git repository ready to push. |
| `y` | A `bp-*` module of the `chenile-gen/jgen` build: parent `org.chenile.jgen:jgen` at `${revision}` with `../pom.xml`. Generate it into `chenile-gen/jgen` and add it to the modules there (see Step 7). |

Either way the Java package is built from the configuration, exactly as for `chenile-service`:
`<com>.<company>.<org>.<blueprintName>`.

### What `jgen-blueprint` Generates

The scaffold generator creates a project with the usual blueprint layout (`com/company/org` come from the
configuration):

```text
bp-<blueprintName>/
  pom.xml
  src/main/java/<com>/<company>/<org>/<blueprintName>/package-info.java
  src/main/java/<com>/<company>/<org>/<blueprintName>/Init<BlueprintName>Blueprint.java
  src/main/resources/META-INF/blueprint.json
  src/main/resources/<blueprintName>-template/...
  src/test/java/<com>/<company>/<org>/<blueprintName>/<BlueprintName>BlueprintTest.java
```

The generated files come from the templates under:

`bp-jgen-blueprint/src/main/resources/blueprint-template`

A blueprint ships no extensions. To write a path tag, language pack or template engine, use `jgen-extension`
(see "Creating an Extension With `jgen-extension`" below).

### Step 1: Generate the Skeleton

Build the repository first:

```bash
make all
```

Generate a sample input file for the scaffold generator:

```bash
jgen-cli/bin/jgen.sh -g jgen-blueprint -o new-blueprint
```

Edit the file. Example:

```json
{
  "blueprint": "jgen-blueprint",
  "blueprintName": "invoice",
  "destFolder": "./output",
  "buildInJgen": "n",
  "standaloneRepo": "n",
  "groupId": "com.mycompany.myorg",
  "blueprintVersion": "0.1.0",
  "security": "n",
  "jpa": "y",
  "cloudSwitchEnabled": "n"
}
```

Run the generator:

```bash
jgen-cli/bin/jgen.sh -f new-blueprint/input-file.json
```

That produces a new project such as:

```text
./output/bp-invoice
```

### Step 2: Understand What You Still Need To Do

The generated module is only a starting point. It gives you:

- a Maven module
- a blueprint descriptor
- an init hook class
- a Java package

It does not give you the actual blueprint template tree that defines what your new blueprint should generate.

You still need to:

1. create the template folder declared in the generated `META-INF/blueprint.json`
2. put the actual generated project structure under that folder
3. adjust the input fields for your use case
4. fix and extend the generated init hook
5. wire the new module into the parent build and CLI

### Step 3: Add the Template Tree

In the generated `META-INF/blueprint.json`, you will see a `templateFolder` such as:

```json
"templateFolder": "invoice-template"
```

Create that folder under:

```text
src/main/resources/invoice-template/
```

This folder should contain the file and directory structure that your blueprint will generate. Use the existing modules such as `bp-service` or `bp-wfservice` as references.

For example, if your blueprint is meant to generate a project called `invoice-service`, your resource tree may contain folders like:

```text
src/main/resources/invoice-template/__invoice__/__invoice__-service/...
```

At generation time, placeholders in these paths are replaced from the input map.

### Step 4: Edit the Generated `blueprint.json`

The generated blueprint descriptor is the CLI contract for your blueprint. It defines:

- the blueprint name
- its description
- the template folder
- the fields the user must supply
- optional feature flags

You should edit the generated `src/main/resources/META-INF/blueprint.json` so the fields reflect your domain.

For example, if your blueprint generates an invoice module, you might want fields like:

- `invoice`
- `invoiceVersion`
- `destFolder`
- `security`
- `jpa`

If your blueprint needs an external definition file, you can add a `FILE` field.

If the generated template depends on a Chenile capability introduced after the
oldest supported release, add a top-level `sinceVersion` property. JGen will
then reject generation before it invokes the blueprint hook or copies templates
for a config whose `chenileVersion` is too old.

### Step 5: Fix and Extend the Init Hook

The generated init class is a stub, not a finished implementation.

Its job is to populate derived values in the template map before file generation starts. Typical examples are:

- capitalized names such as `Invoice`
- derived package fragments
- parsed XML or JSON content
- post-generation copy logic

One important detail: the current scaffolded init template does not fully line up with the generated `blueprint.json`. You should review it immediately after generation and make sure it reads the correct field names from the map.

For a simple blueprint, a good init hook often looks like the existing service blueprint:

```java
public void init(BlueprintConfig blueprintConfig) {
    blueprintConfig.postInputCaptureHook = (Map<String,Object> map) -> {
        String invoice = (String) map.get("invoice");
        map.put("Invoice", CapUtils.capitalizeFirst(invoice));
    };
}
```

If you need more advanced behavior, look at:

- `bp-service` for simple field derivation
- `bp-wfcustom` for XML parsing and structured map enrichment
- `bp-batch` for file-driven preprocessing plus post-generation copy behavior

### Step 6: Use the Template Conventions

Your blueprint templates can use the same conventions as the built-in blueprints:

- `.mustache` files for templated file contents
- `__name__` placeholders in filenames and folder names
- `_DoT_` in filenames and folder names for dotfiles such as `_DoT_gitignore`
- `%%key=value%%` folders for conditional inclusion
- `.filelist` files when one template needs to emit multiple files

These features are implemented by the shared processor chain in `jgen-base`, so your blueprint gets them automatically.

### Step 7: Make It Available to JGen

A self-contained blueprint (`buildInJgen` = `n`) needs no wiring: `mvn package`, then copy
`target/bp-<blueprintName>-*.jar` into `~/.jgen/blueprints/` (or publish it on GitHub and use
`jgen -g github:<owner>/<repo>`).

For a module of this build (`buildInJgen` = `y`), generated into `chenile-gen/jgen`, add it to the build so that the
CLI in this repository ships it.

Update the root `pom.xml`:

- add the new module under `<modules>`
- add it under `<dependencyManagement>` if you want it managed like the existing blueprints

Update `jgen-cli/pom.xml`:

- add the new blueprint module as a dependency

This is required because blueprint discovery is classpath-based. If the module is not on the CLI classpath, the registry will not see its `META-INF/blueprint.json`.

### Step 8: Test the New Blueprint

Once the module is wired in:

1. rebuild the repository
2. generate a sample input JSON for your new blueprint with `-g`
3. run it with `-f`
4. inspect the generated output tree
5. iterate on the template folder and init hook until the generated output is correct

The fastest way to debug a blueprint is usually:

1. confirm the input map is correct
2. confirm the template resource tree matches the intended output shape
3. inspect conditional folders and placeholder names
4. inspect the generated output tree after one run

## Where The Real Logic Lives

The most important thing to understand when working on this repository is that the Java code is only half of the system.

- `jgen-base` defines the generation framework
- `jgen-cli` handles user interaction and input files through an [OWIZ CLI flow](docs/cli-orchestration.md)
- the blueprint modules define the actual generated output

In practice, many user-visible changes come from editing template resources rather than changing Java classes. If a generated file is wrong, the first place to look is usually the blueprint template tree that produced it.

## Notes for Contributors

- If you want to add a new generator, follow the `bp-*` module pattern.
- If you want to change global generation behavior, start in `jgen-base`.
- If a generated project looks wrong for only one blueprint, inspect that blueprint's resource templates first. Much of the repository's behavior is encoded in templates rather than Java logic.

## Generated Git repositories (2.5.1)

Any blueprint can have JGen make its output a local Git repository, with no code:

- **Turning it on:** `initGit` = `true` in the input map, either as a BOOLEAN input or set by a hook.
- **What JGen does:** after generation, `git init` (branch `main`), add everything, and one commit.
- **Connecting to GitHub:** if `blueprint.json` names a `gitRepositoryField` (an input with validation
  `GITHUB_REPOSITORY`) and that input has a value, it becomes the `origin` remote.
- **Remote style:** SSH by default, or HTTPS with `"gitRemoteProtocol": "https"` in the config.
- **What it never does:** create the GitHub repository or push. It also never sets a commit author.

See https://jgen.chenile.org/authoring/#generating-a-git-repository-initgit
