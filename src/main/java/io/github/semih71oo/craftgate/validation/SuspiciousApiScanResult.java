package io.github.semih71oo.craftgate.validation;

import java.util.List;

/**
 * Result of a conservative static scan for potentially sensitive Java API references.
 * Findings are review indicators, not proof of malicious behavior.
 */
public record SuspiciousApiScanResult(
        Status status,
        int scannedClasses,
        List<Finding> findings,
        String message) {

    public SuspiciousApiScanResult {
        findings = List.copyOf(findings);
    }

    public enum Status {
        CLEAN, SUSPICIOUS, INCONCLUSIVE, SKIPPED
    }

    public enum Severity {
        INFO, MEDIUM, HIGH
    }

    public Severity highestSeverity() {
        return findings.stream().map(Finding::severity)
                .max(Enum::compareTo).orElse(Severity.INFO);
    }

    public record Finding(
            String ruleId,
            String category,
            String classEntry,
            String evidence,
            String explanation,
            Severity severity) {
    }

    public static SuspiciousApiScanResult skipped(String message) {
        return new SuspiciousApiScanResult(Status.SKIPPED, 0, List.of(), message);
    }
}
