# AGENTS.md

## CraftGate Agent Rules

These rules apply to all AI agents and automated contributors working in this repository.

1. **Stay within project scope.** CraftGate is a release-quality checker for Minecraft Paper plugins. Do not add unrelated features or silently change the project's purpose.

2. **Treat plugin JARs as untrusted input.** Never execute, load, or instantiate code from a scanned JAR. Inspect archive entries and metadata only.

3. **Keep analysis local and read-only.** Do not upload scanned files, modify them, delete them, or make network requests during a scan unless the maintainer explicitly approves a clearly documented feature.

4. **Make every check explainable.** Each finding must identify the check, severity, affected file or archive entry when available, evidence, and a practical remediation suggestion.

5. **Separate facts from uncertainty.** Do not report a warning or heuristic as a confirmed defect. Use clear statuses and explain limitations.

6. **Support both beginners and experienced developers.** Provide a short plain-language explanation and retain precise technical details for every meaningful finding.

7. **Validate archive input defensively.** Handle malformed, oversized, duplicated, or unexpected JAR entries safely. Avoid unbounded memory use and assumptions about archive contents.

8. **Test behavior, including failure cases.** Add or update automated tests for each new check and bug fix. Include valid, invalid, and malformed input cases where relevant.

9. **Keep dependencies minimal and trustworthy.** Before adding a dependency, explain why it is needed, check its maintenance and license, and prefer standard Java APIs when practical.

10. **Preserve compatibility deliberately.** Document the Java runtime requirement separately from the Java version targeted by a scanned plugin. Do not claim support for a platform or metadata format until tests verify it.

11. **Keep documentation in sync.** Update README, usage examples, and relevant documentation when behavior, options, output, or supported formats change. Never document an unimplemented feature as available.

12. **Be honest and request maintainer approval for major changes.** Do not claim code was tested unless it was. Do not invent project decisions, credentials, releases, or security guarantees. Ask before changing architecture, license, public interfaces, or release policy.

## Working principles

- Prefer small, reviewable changes over large rewrites.
- Keep terminal and JSON reports consistent.
- Make checks deterministic where possible.
- Do not suppress errors merely to make a build pass.
- Explain any assumptions and limitations in pull requests or commit summaries.
