# CraftGate

CraftGate is a release-quality checker for Minecraft Paper plugin JAR files.

It performs read-only checks and never loads or executes classes from the inspected plugin.

## Current checks

- Verifies that the JAR archive can be read.
- Finds and parses the root-level `plugin.yml`.
- Checks the required `name`, `version`, and `main` metadata.
- Checks whether the declared main-class file exists in the JAR.
- Reads Java class-file headers and reports the highest bytecode version among root-level classes.
- Excludes `META-INF/versions/` entries when determining the base bytecode version of multi-release JARs.
- Optionally compares the detected bytecode requirement with a selected server Java version.

The bytecode check inspects class headers only; it does not analyze every possible runtime dependency or prove that a plugin will work correctly on every server. For multi-release JARs, the target comparison uses root-level classes and excludes versioned entries. These checks are an initial release-quality baseline, not a guarantee that a plugin is safe or will work correctly on every server.

## Requirements

- Java 21 or newer to run CraftGate.

## Build

With Gradle 8.14 installed:

```bash
gradle clean test distZip
```

The distribution ZIP is created in `build/distributions/`.

## Run

Extract the distribution ZIP. On Linux or macOS:

```bash
./craftgate-0.1.0-SNAPSHOT/bin/craftgate path/to/plugin.jar
```

To check compatibility with a server running Java 21:

```bash
./craftgate-0.1.0-SNAPSHOT/bin/craftgate --target-java 21 path/to/plugin.jar
```

On Windows, use `craftgate.bat` in the same way:

```bat
craftgate-0.1.0-SNAPSHOT\bin\craftgate.bat --target-java 21 path\to\plugin.jar
```

The command exits with:
- `0` when all requested checks pass.
- `1` when validation finds a problem, including bytecode newer than the selected target.
- `2` when the command arguments are invalid.

## Safety

CraftGate inspects archive entries and metadata only. It does not load or execute plugin classes. A successful result means only that the current checks passed; it is not a security audit.
