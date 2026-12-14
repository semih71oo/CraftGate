package io.github.semih71oo.craftgate.validation;

/**
 * Shared counts for the severities assigned by the current validation checks.
 *
 * Failed archive, descriptor, and main-class checks are critical. Unreadable
 * bytecode and target-Java incompatibility are warnings. Passing checks and
 * the optional missing Paper api-version notice are informational.
 */
public record SeveritySummary(int critical, int warning, int info) {

    public static SeveritySummary from(PluginValidationReport report) {
        int critical = (report.jar().readable() ? 0 : 1)
                + (report.pluginYml().valid() ? 0 : 1)
                + (report.mainClass().found() ? 0 : 1);
        int warning = (report.bytecodeVersion().readable() ? 0 : 1)
                + (Boolean.FALSE.equals(report.bytecodeVersion().compatibleWithTarget()) ? 1 : 0);
        int totalChecks = 4 + (report.bytecodeVersion().targetCompatibilityMessage() != null ? 1 : 0)
                + (report.pluginYml().descriptor() != null
                && report.pluginYml().descriptor().apiVersion() == null ? 1 : 0);
        int info = totalChecks - critical - warning;
        return new SeveritySummary(critical, warning, info);
    }
}
