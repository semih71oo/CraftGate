# Contributing to CraftGate

Thank you for considering a contribution to CraftGate. Contributions should make plugin JAR inspection more reliable, understandable, and safe.

## Before you start

- Read [README.md](README.md) to understand the current checks and their limitations.
- Read [AGENTS.md](AGENTS.md) before making changes. Its safety and project-scope rules apply to every contribution.
- For a substantial change, open an issue first so the proposed behavior can be discussed before implementation.

## Development requirements

- Java 21 or newer
- Gradle 8.14

Clone the repository, then run the full verification and packaging task:

```bash
gradle --no-daemon clean test distZip
```

The distribution ZIP is generated under `build/distributions/`.

## Contribution guidelines

- Keep pull requests focused and small.
- Do not execute, load, or instantiate classes from scanned plugin JARs.
- Keep scanning local and read-only. Do not add network access to the scan path.
- Treat every JAR and metadata file as untrusted input.
- Prefer standard Java APIs; explain and justify any new dependency.
- Keep terminal output, JSON output, tests, and documentation consistent.
- Distinguish confirmed validation failures from warnings and limitations.
- Never describe a passing scan as a security audit or runtime guarantee.

## Tests

Add or update automated tests for behavior changes and bug fixes. Include malformed and failure cases where relevant. Do not claim a change is tested unless the relevant tests have actually run.

GitHub Actions runs the repository's build, test, and distribution packaging checks for pushes to `main` and pull requests targeting `main`.

## Pull requests

A pull request should explain:

1. What changed and why.
2. Which issue it addresses, if applicable.
3. How the change was tested.
4. Any compatibility impact, limitations, or follow-up work.

Please keep unrelated formatting or refactoring out of a focused bug-fix pull request.

## Reporting bugs

For ordinary bugs and feature proposals, use the repository's GitHub Issues. Include the CraftGate version, Java version, operating system, exact command, expected behavior, actual behavior, and a sanitized error message where possible.

Do not publish private data, credentials, or untrusted plugin files containing information you are not authorized to share in an issue.
