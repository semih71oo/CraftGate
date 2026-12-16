# Changelog

All notable changes to CraftGate are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project uses semantic versioning.

## [0.1.0] - Unreleased

### Added
- Added CI smoke coverage against checksum-verified EssentialsX and LuckPerms Paper plugin JAR fixtures; plugin code is not executed.
- Read-only validation for Bukkit-compatible `plugin.yml` and Paper-native `paper-plugin.yml` descriptors.
- Validation for required plugin metadata, declared main classes, dependency declarations, and supported Paper API-version syntax.
- Java bytecode compatibility checks, including multi-release JAR handling and preview-feature reporting.
- Heuristic static review of class-file API references and archive entry names, with severity levels and explicit scan limitations.
- JSON reports with check results, remediation guidance, severity summaries, and security-review details.
- English and Turkish language selection, saved between launches, plus beginner-friendly command guidance.
- Gradle distribution packages with launchers for Windows, Linux, and macOS, accompanied by SHA-256 checksum files.
- Automated CI coverage for Java 21, Java 24, and Windows wrapper compatibility.
- Contribution guidance, issue templates, an Apache License 2.0, and a security vulnerability reporting policy.

### Fixed
- Windows consoles without advertised ANSI support display plain text instead of raw ANSI escape sequences.
- Terminal colors respect interactive-console detection, `NO_COLOR`, and `TERM=dumb`.

### Security
- Scanned plugin classes are inspected as archive data; CraftGate does not load or execute them.
- Static findings are heuristic indicators and are not a malware verdict or proof that a plugin is safe.
