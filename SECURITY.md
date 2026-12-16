# Security Policy

## Supported versions

Security fixes are prioritized for the latest published CraftGate release.
Older releases may not receive fixes; users should upgrade to the latest release
before requesting support. Development builds from the `main` branch are provided
without a release support guarantee.

## Reporting a vulnerability

Please do not publish suspected vulnerabilities in a public issue or pull request.

If GitHub's private vulnerability reporting is enabled for this repository, use
the repository's **Security → Report a vulnerability** option.

If private reporting is unavailable, contact the repository maintainer through
the GitHub profile at https://github.com/semih71oo and ask for a private channel
to share the report. Do not include exploit details in a public message.

When reporting, include:
- The affected CraftGate version or commit.
- The Java runtime and operating system.
- A concise description of the suspected issue and its impact.
- Reproduction steps and a minimal test archive or example, if safe to share.
- Any suggested mitigation.

Please allow the maintainer reasonable time to investigate and prepare a fix
before sharing vulnerability details publicly. No fixed response or resolution
time is guaranteed.

## Scope and limitations

CraftGate performs static checks on plugin JAR archives. It does not execute or
load inspected plugin code, and its heuristic findings are not proof that a
plugin is malicious or safe. A clean result does not guarantee that a plugin is
free of vulnerabilities, malware, or harmful behavior.

Reports about vulnerabilities in a scanned third-party plugin should be
directed to that plugin's maintainer, not treated as a vulnerability in
CraftGate itself, unless the issue demonstrates a flaw in CraftGate's handling
of untrusted archives or its own behavior.
