package io.github.semih71oo.craftgate;

import io.github.semih71oo.craftgate.validation.PluginDescriptor;
import io.github.semih71oo.craftgate.validation.PluginValidationReport;
import io.github.semih71oo.craftgate.validation.SeveritySummary;
import io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Writes a deterministic JSON representation of a validation report.
 */
final class JsonReportWriter {

    private JsonReportWriter() {
    }

    static void write(Path output, Path jar, PluginValidationReport report) throws IOException {
        Files.writeString(output, toJson(jar, report), StandardCharsets.UTF_8);
    }

    static String toJson(Path jar, PluginValidationReport report) {
        StringBuilder json = new StringBuilder();
        json.append("{\n");
        field(json, "schemaVersion", "1", true, 1);
        field(json, "tool", quote("CraftGate"), true, 1);
        field(json, "file", quote(jar.toAbsolutePath().normalize().toString()), true, 1);
        String overallResult = !report.valid() ? "FAIL"
                : report.suspiciousApiScan().status() == SuspiciousApiScanResult.Status.SUSPICIOUS
                || report.suspiciousApiScan().status() == SuspiciousApiScanResult.Status.SKIPPED
                ? "REVIEW" : "PASS";
        field(json, "result", quote(overallResult), true, 1);
        field(json, "securityReviewStatus", quote(report.suspiciousApiScan().status().name()), true, 1);

        boolean hasTargetCompatibility = report.bytecodeVersion().targetCompatibilityMessage() != null;
        boolean missingApiVersion = report.pluginYml().descriptor() != null
                && report.pluginYml().descriptor().apiVersion() == null;
        boolean hasSecurityScan = report.suspiciousApiScan().status() != SuspiciousApiScanResult.Status.SKIPPED;

        json.append("  \"checks\": [\n");
        check(json, "jar_archive", report.jar().readable(), "CRITICAL", report.jar().message(),
                "Provide a readable, non-empty JAR archive.", true);
        String metadataFile = report.pluginYml().metadataFile() == null
                ? "plugin.yml" : report.pluginYml().metadataFile();
        String metadataCheckId = "paper-plugin.yml".equals(metadataFile)
                ? "paper_plugin_yml" : "plugin_yml";
        check(json, metadataCheckId, report.pluginYml().valid(), "CRITICAL",
                report.pluginYml().valid() ? "Required metadata is valid."
                        : ("paper-plugin.yml".equals(metadataFile)
                        ? "One or more required paper-plugin.yml fields are missing or invalid."
                        : "One or more required plugin.yml fields are missing or invalid."),
                report.pluginYml().valid()
                        ? "No action is required."
                        : String.join(" ", report.pluginYml().errors()), true);
        check(json, "main_class", report.mainClass().found(), "CRITICAL", report.mainClass().message(),
                "Ensure the declared main class exists inside the JAR.", true);
        check(json, "bytecode", report.bytecodeVersion().readable(), "WARNING",
                report.bytecodeVersion().message(),
                "Verify the class files and build output with the intended Java toolchain.",
                hasTargetCompatibility || missingApiVersion || hasSecurityScan);
        if (hasTargetCompatibility) {
            check(json, "target_java_compatibility",
                    Boolean.TRUE.equals(report.bytecodeVersion().compatibleWithTarget()), "WARNING",
                    report.bytecodeVersion().targetCompatibilityMessage(),
                    "Build the plugin for a Java version supported by the target server.",
                    missingApiVersion || hasSecurityScan);
        }
        if (missingApiVersion) {
            check(json, "paper_api_version_metadata", true, "INFO",
                    "The optional api-version field is not specified; Paper may treat this as a legacy plugin.",
                    "Consider declaring a quoted api-version after verifying the Paper API target.", hasSecurityScan);
        }
        if (hasSecurityScan) {
            securityReviewCheck(json, report.suspiciousApiScan(), false);
        }
        json.append("  ],\n");

        SeveritySummary summary = SeveritySummary.from(report);
        json.append("  \"severitySummary\": {\n");
        field(json, "critical", Integer.toString(summary.critical()), true, 2);
        field(json, "warning", Integer.toString(summary.warning()), true, 2);
        field(json, "info", Integer.toString(summary.info()), false, 2);
        json.append("  },\n");

        PluginDescriptor descriptor = report.pluginYml().descriptor();
        json.append("  \"plugin\": ");
        if (descriptor == null) {
            json.append("null,\n");
        } else {
            json.append("{\n");
            field(json, "metadataFile", quote(descriptor.metadataFile()), true, 2);
            field(json, "name", quote(descriptor.name()), true, 2);
            field(json, "version", quote(descriptor.version()), true, 2);
            field(json, "main", quote(descriptor.main()), true, 2);
            field(json, "apiVersion", nullableString(descriptor.apiVersion()), true, 2);
            field(json, "depend", stringArray(descriptor.depend()), true, 2);
            field(json, "softdepend", stringArray(descriptor.softdepend()), true, 2);
            field(json, "loadbefore", stringArray(descriptor.loadbefore()), true, 2);
            field(json, "bootstrapper", nullableString(descriptor.bootstrapper()), true, 2);
            field(json, "loader", nullableString(descriptor.loader()), true, 2);
            json.append("    \"paperDependencies\": [\n");
            for (int i = 0; i < descriptor.paperDependencies().size(); i++) {
                var dependency = descriptor.paperDependencies().get(i);
                json.append("      {\n");
                field(json, "section", quote(dependency.section()), true, 4);
                field(json, "name", quote(dependency.name()), true, 4);
                field(json, "load", quote(dependency.load()), true, 4);
                field(json, "required", Boolean.toString(dependency.required()), true, 4);
                field(json, "joinClasspath", Boolean.toString(dependency.joinClasspath()), false, 4);
                json.append("      }").append(i + 1 < descriptor.paperDependencies().size() ? "," : "").append("\n");
            }
            json.append("    ]\n");
            json.append("  },\n");
        }

        json.append("  \"bytecode\": {\n");
        field(json, "classFileMajorVersion", nullableNumber(report.bytecodeVersion().classFileMajorVersion()), true, 2);
        field(json, "javaVersion", nullableString(report.bytecodeVersion().javaVersion()), true, 2);
        field(json, "targetJavaVersion", nullableNumber(report.bytecodeVersion().targetJavaVersion()), true, 2);
        field(json, "compatibleWithTarget", nullableBoolean(report.bytecodeVersion().compatibleWithTarget()), false, 2);
        json.append("  },\n");

        SuspiciousApiScanResult scan = report.suspiciousApiScan();
        json.append("  \"securityScan\": {\n");
        field(json, "status", quote(scan.status().name()), true, 2);
        field(json, "scannedClasses", Integer.toString(scan.scannedClasses()), true, 2);
        field(json, "message", quote(scan.message()), true, 2);
        json.append("    \"findings\": [\n");
        for (int i = 0; i < scan.findings().size(); i++) {
            SuspiciousApiScanResult.Finding finding = scan.findings().get(i);
            json.append("      {\n");
            field(json, "ruleId", quote(finding.ruleId()), true, 4);
            field(json, "category", quote(finding.category()), true, 4);
            field(json, "classEntry", quote(finding.classEntry()), true, 4);
            field(json, "evidence", quote(finding.evidence()), true, 4);
            field(json, "severity", quote(finding.severity().name()), true, 4);
            field(json, "explanation", quote(finding.explanation()), false, 4);
            json.append("      }").append(i + 1 < scan.findings().size() ? "," : "").append("\n");
        }
        json.append("    ]\n");
        json.append("  },\n");

        json.append("  \"warnings\": [\n");
        for (int i = 0; i < report.pluginYml().warnings().size(); i++) {
            json.append("    ").append(quote(report.pluginYml().warnings().get(i)))
                    .append(i + 1 < report.pluginYml().warnings().size() ? "," : "").append("\n");
        }
        json.append("  ],\n");

        json.append("  \"limitations\": [\n");
        json.append("    ").append(quote("Static inspection only; plugin code is never loaded or executed.")).append(",\n");
        json.append("    ").append(quote("Sensitive API references can be legitimate and are not proof of malware.")).append(",\n");
        json.append("    ").append(quote("A clean result only means that the current limited indicator set found no matches; it is not proof of safety.")).append("\n");
        json.append("  ]\n");
        json.append("}\n");
        return json.toString();
    }

    private static void check(StringBuilder json, String id, boolean passed, String severity,
                              String message, String remediation, boolean comma) {
        json.append("    {\n");
        field(json, "id", quote(id), true, 3);
        field(json, "status", quote(passed ? "PASS" : "FAIL"), true, 3);
        field(json, "severity", quote(passed ? "INFO" : severity), true, 3);
        field(json, "message", quote(message), true, 3);
        field(json, "remediation", quote(remediation), false, 3);
        json.append("    }").append(comma ? "," : "").append("\n");
    }

    private static void securityReviewCheck(StringBuilder json, SuspiciousApiScanResult scan, boolean comma) {
        boolean clean = scan.status() == SuspiciousApiScanResult.Status.CLEAN;
        String status = clean ? "PASS" : scan.status() == SuspiciousApiScanResult.Status.SUSPICIOUS
                ? "REVIEW" : "INCONCLUSIVE";
        json.append("    {\n");
        field(json, "id", quote("suspicious_api_references"), true, 3);
        field(json, "status", quote(status), true, 3);
        String severity = clean ? "INFO"
                : scan.status() == SuspiciousApiScanResult.Status.SUSPICIOUS
                ? scan.highestSeverity().name() : "WARNING";
        field(json, "severity", quote(severity), true, 3);
        field(json, "message", quote(scan.message()), true, 3);
        field(json, "remediation", quote("Manually review each listed API reference in context; an API reference alone is not proof of malicious behavior."), false, 3);
        json.append("    }").append(comma ? "," : "").append("\n");
    }

    private static void field(StringBuilder json, String name, String value, boolean comma, int indent) {
        json.append("  ".repeat(indent)).append(quote(name)).append(": ").append(value)
                .append(comma ? "," : "").append("\n");
    }

    private static String nullableString(String value) {
        return value == null ? "null" : quote(value);
    }

    private static String nullableNumber(Number value) {
        return value == null ? "null" : value.toString();
    }

    private static String nullableBoolean(Boolean value) {
        return value == null ? "null" : value.toString();
    }

    private static String stringArray(Iterable<String> values) {
        StringBuilder result = new StringBuilder("[");
        boolean first = true;
        for (String value : values) {
            if (!first) result.append(", ");
            result.append(quote(value));
            first = false;
        }
        return result.append("]").toString();
    }

    private static String quote(String value) {
        StringBuilder escaped = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            if (character == '"') {
                escaped.append("\\\"");
            } else if (character == '\\') {
                escaped.append("\\\\");
            } else if (character == '\b') {
                escaped.append("\\b");
            } else if (character == '\f') {
                escaped.append("\\f");
            } else if (character == '\n') {
                escaped.append("\\n");
            } else if (character == '\r') {
                escaped.append("\\r");
            } else if (character == '\t') {
                escaped.append("\\t");
            } else if (character < 0x20) {
                escaped.append('\\').append('u')
                        .append(String.format("%04x", (int) character));
            } else {
                escaped.append(character);
            }
        }
        return escaped.append('"').toString();
    }
}
