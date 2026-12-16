# CraftGate

CraftGate is a beginner-friendly release-quality checker for Minecraft Paper plugin JAR files.

It performs read-only checks and never loads or executes classes from the inspected plugin.

## Current checks

- Verifies that the JAR archive can be read.
- Finds and parses either the root-level `plugin.yml` (Bukkit-compatible format) or `paper-plugin.yml` (Paper-native format).
- Validates Paper-native `dependencies.bootstrap` and `dependencies.server` mappings, including each dependency's `load`, `required`, and `join-classpath` options.
- Validates optional Paper `bootstrapper` and `loader` class-name syntax; it does not load those classes or confirm that their class files exist.
- Validates optional `depend`, `softdepend`, and `loadbefore` lists, including malformed entries, duplicates, self-dependencies, and required/optional overlap.
- Checks the required `name`, `version`, and `main` metadata.
- Validates an optional Paper `api-version` using numeric `major.minor` or `major.minor.patch` format (starting at 1.13). Quoted versions are preferred. Canonical unquoted numeric `major.minor` values (for example `1.13`) are accepted with a warning; values YAML would reinterpret (for example `1.20` as `1.2`) are rejected. If omitted, CraftGate reports the legacy-metadata notice without failing validation.
- Checks whether the declared main-class file exists in the JAR.
- Reads Java class-file headers and reports the highest bytecode version among root-level classes.
- Excludes `META-INF/versions/` entries when determining the base bytecode version of multi-release JARs.
- Optionally compares the detected bytecode requirement with a selected server Java version.
- Detects Java preview-feature class files and reports their exact Java-release and `--enable-preview` requirement; it does not assume the server has preview flags enabled.

- Performs a static suspicious-API review by inspecting Java class-file constant-pool references for process execution, dynamic class loading, reflection, network access, and native-library loading.
- Reviews archive entry names for suspicious resource-name indicators, executable/script/nested-archive file extensions, and unsafe absolute or parent-traversal paths that may escape an extraction directory in other tools.

When a JAR contains `paper-plugin.yml`, CraftGate uses that file as the primary descriptor for its Paper-targeted checks. If both descriptor files are present, `plugin.yml` is not independently validated by this version; CraftGate does not claim that the Bukkit-compatible metadata is also valid. Paper's native plugin format is documented by PaperMC as experimental and is not a drop-in replacement for `plugin.yml`. See the [Paper plugins documentation](https://docs.papermc.io/paper/dev/getting-started/paper-plugins/).

The suspicious-API review is heuristic triage, not malware detection. Sensitive APIs and file names can appear in legitimate plugins, so findings require manual review and are not proof of malicious behavior. CraftGate does not load or execute scanned classes. The scan has defensive limits on archive entries, class count, class-file size, total class bytes, and finding count; if a limit or parsing problem prevents a complete scan, the result is reported as inconclusive rather than clean.

API-version validation checks metadata syntax only; it does not prove that the plugin uses the declared API correctly or that it will run on a particular Paper server. Dependency checks validate metadata declared in the selected descriptor; they do not confirm that other dependency plugins are installed. Paper-native dependency options are checked for supported section names and option types, but CraftGate does not simulate Paper's load-order resolution. The bytecode check inspects class headers only; it does not analyze every possible runtime dependency or prove that a plugin will work correctly on every server. Preview-feature class files require the exact Java release that produced them and JVM preview features enabled; CraftGate treats a selected target as incompatible unless those runtime settings can be independently verified. These checks are an initial release-quality baseline, not a guarantee that a plugin is safe or will work correctly on every server.

## Limitations / Sınırlamalar

- CraftGate does not perform definitive malware detection and cannot guarantee that a plugin is safe. A `CLEAN` result means only that the current checks did not find indicators that require review.
- Nested archive contents are not opened or scanned. Entries ending in `.jar` or `.zip` are flagged by their file names only; other nested-archive naming patterns such as `.jarinjar` are not currently recognized by this filename rule. A `CLEAN` result does not mean code inside a nested archive is clean.
- Security findings are heuristic indicators based on the current rules. They can produce false positives or miss harmful behavior, and results may change as the rules evolve.
- CraftGate inspects class-file metadata and selected constant-pool references; it does not execute plugin code, perform dynamic analysis, or prove runtime behavior.

## Finding severity

CraftGate labels findings with three severity levels:

- `CRITICAL`: a core validation requirement failed, such as an unreadable JAR, invalid required metadata, or a missing declared main class.
- `WARNING`: a Java bytecode or selected target-Java compatibility check needs attention. These findings describe compatibility evidence, not a confirmed security vulnerability.
- `INFO`: a check passed or CraftGate found a low-confidence indicator, such as a reflection or networking API reference. INFO-only scanner findings do not change the scan status from `CLEAN`.
- `MEDIUM`: a suspicious resource name, executable/script/nested-archive file type, or absolute/parent-traversal archive path was found. The scan status becomes `SUSPICIOUS` and the entry should be reviewed manually.
- `HIGH`: a higher-risk API reference was found, such as process execution or dynamic class loading. The scan status becomes `SUSPICIOUS` and the finding requires manual review.

JSON check entries include `severity` and a practical `remediation` suggestion. Severity is a prioritization aid; it is not a security score or proof that a plugin is safe or unsafe.

The optional Paper API compatibility workflow resolves the dynamic dependency version `26.3.build.+`. Because this is not pinned to one build, a newly published Paper build can change the resolved API and cause the workflow to fail even when CraftGate's source code has not changed.

## Real Paper API integration check

The dedicated GitHub Actions workflow compiles a small plugin against the current Paper API, packages the compiled class and descriptor into a real JAR, then runs CraftGate against that JAR with the matching target Java version. This verifies compatibility with the actual Paper API classpath; it does not start a Paper server or execute the plugin.

The workflow runs on relevant source changes and pull requests, and can also be started manually from the GitHub Actions page.

## Published third-party plugin smoke tests

A separate GitHub Actions workflow downloads checksum-verified, version-pinned Paper plugin fixtures from their publishers and scans them with CraftGate:

- [EssentialsX 2.22.0](https://github.com/EssentialsX/Essentials/releases/tag/2.22.0)
- [LuckPerms 5.5.95 Bukkit/Paper build](https://modrinth.com/plugin/luckperms/versions)

The workflow checks that each archive is readable, required metadata and its declared main class pass validation, and a JSON security-review report is produced. It does not start a Minecraft server or load/execute either plugin. Network access is used only by the CI workflow to obtain the pinned test fixtures; CraftGate's actual scan remains local and read-only. These two fixtures are compatibility smoke tests, not an exhaustive audit or proof that either plugin is safe.

## Requirements

- Java 21 or newer to run CraftGate.

## Build

The Gradle Wrapper downloads and uses the pinned Gradle 8.14 distribution, so a separate Gradle installation is not required. Java 21 or newer must be installed.

On Windows, run:

```bat
.\gradlew.bat clean test distZip
```

On Linux or macOS, run:

```bash
./gradlew clean test distZip
```

The distribution ZIP is created in `build/distributions/`. The build also writes a matching `.sha256` file beside the ZIP; verify it with `sha256sum --check` on Linux/macOS or an equivalent SHA-256 tool on Windows.

## Run

Extract the distribution ZIP. On Windows, use `CraftGate.bat`:

```bat
CraftGate-0.1.0\bin\CraftGate.bat
```

On Linux or macOS, use the `CraftGate` launcher in the `bin` directory.

For the command examples below, run them from the extracted `bin` directory. On Windows, use `CraftGate.bat` instead of `./CraftGate`.

## Language selection

On the first launch, choose a language:

```text
==============================================
                  CRAFTGATE
==============================================
Select Language / Dil Seçin
1. English
2. Türkçe
>
```

CraftGate saves the selection in the user's home directory at `.craftgate/language`. Future launches use the saved language automatically.

To change the saved language at any time, run:

```text
./CraftGate --language
```

This opens the language menu again and saves the new choice.

## Beginner-friendly commands

After choosing a language, show the help screen:

```text
./CraftGate --help
```

Create a machine-readable JSON report:

```text
./CraftGate --json reports/example.json plugins/example.jar
```

You can combine JSON output with the target Java check:

```text
./CraftGate --target-java 21 --json reports/example.json plugins/example.jar
```

The JSON report uses schema version `1` and includes the overall result, individual check statuses and messages, parsed plugin metadata, bytecode details, and explicit limitations. It also includes a `severitySummary` object with counts of validation checks labeled `critical`, `warning`, and `info`; this summary does not replace the individual scanner finding severities. Security-review data is provided in `securityReviewStatus` and `securityScan`, including scan status, inspected class count, findings, and limitations. Each `securityScan.findings` entry carries its own `INFO`, `MEDIUM`, or `HIGH` severity. CraftGate writes UTF-8 JSON and refuses to use the scanned JAR itself as the report destination. The report contains static-analysis results only; a passing result is not a security audit or a runtime guarantee.

Check a plugin against a server's Java version:

```text
./CraftGate --target-java 21 plugins/example.jar
```

If you do not know the Java version or JAR path, start the guided prompts:

```text
./CraftGate --target-java
```

CraftGate explains how to find the Java version with `java -version`, then asks for the plugin JAR path. On Windows, you can drag the JAR file from File Explorer into the Command Prompt to enter its path.

The command exits with:
- `0` when all requested checks pass.
- `1` when validation finds a problem, including bytecode newer than the selected target.
- `2` when the command arguments or interactive input are invalid.

`--help`, `-h`, and `--yardim` print the help screen and exit with `0`. Starting CraftGate without a JAR path, or with an unknown option, also prints the help screen but exits with `2` because the command was not usable as written.

## Colored output

CraftGate uses ANSI colors only in interactive terminals. Colors are disabled when output is redirected, when `NO_COLOR` is set, or when `TERM=dumb`. On Windows, colors are enabled only when the terminal advertises ANSI support through `WT_SESSION`, `ANSICON`, or `ConEmuANSI=ON`; a plain Command Prompt displays uncolored text.

## Safety

CraftGate inspects archive entries and metadata only. It does not load or execute plugin classes. A successful result means only that the current checks passed; it is not a security audit.

## License

License: **Apache-2.0**. See the [Apache License, Version 2.0](LICENSE).
