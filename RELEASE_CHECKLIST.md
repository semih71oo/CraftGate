# CraftGate 0.1.0 release checklist

This checklist is a release gate, not a claim that the release has already been published.

## Before tagging

- [ ] Review the final source diff and confirm the project scope and static-only security claims remain accurate.
- [ ] Confirm the Java 21 and Java 24 CI jobs pass.
- [ ] Confirm the Windows Gradle Wrapper compatibility job passes.
- [ ] Confirm the real Paper API compile-and-scan workflow passes.
- [ ] Confirm the real third-party plugin smoke workflow passes for both pinned fixtures.
- [ ] Inspect the uploaded test reports and confirm there are no failed or skipped tests.
- [ ] Download each distribution ZIP and verify its archive integrity and expected launchers/dependencies.
- [ ] Confirm README, CHANGELOG, SECURITY, license, and version metadata agree on 0.1.0.
- [ ] Review the known limitations: static heuristics are not malware detection, and a clean result is not proof of safety.

## Publish

- [ ] Change the 0.1.0 changelog entry from Unreleased to the actual publication date.
- [ ] Create and push the `v0.1.0` tag only after all checks above pass.
- [ ] Create the GitHub release from that tag and attach the verified distribution ZIP.
- [ ] Publish SHA-256 checksums for the release assets.
- [ ] Verify the release page and downloaded assets from a clean browser session.

Do not mark this checklist complete based only on a successful build. The real-plugin workflows and release-asset checks are separate gates.
