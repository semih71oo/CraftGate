package io.github.semih71oo.craftgate;

import io.github.semih71oo.craftgate.validation.BytecodeVersionResult;
import io.github.semih71oo.craftgate.validation.JarValidationResult;
import io.github.semih71oo.craftgate.validation.MainClassResult;
import io.github.semih71oo.craftgate.validation.PluginDescriptor;
import io.github.semih71oo.craftgate.validation.PluginValidationReport;
import io.github.semih71oo.craftgate.validation.PluginYmlResult;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonReportWriterTest {

    @Test
    void escapesQuotesBackslashesAndControlCharacters() {
        PluginDescriptor descriptor = new PluginDescriptor(
                "Test \"Plugin\"",
                "1.0\\release",
                "example.Main",
                null,
                List.of("Core"),
                List.of(),
                List.of());
        PluginValidationReport report = new PluginValidationReport(
                new JarValidationResult(true, "Archive is readable.\nNext line."),
                new PluginYmlResult(true, descriptor, List.of()),
                new MainClassResult(true, "example/Main.class", "Class\tfound."),
                new BytecodeVersionResult(true, 65, "21", null, null, "Bytecode is readable.", null));

        String json = JsonReportWriter.toJson(Path.of("plugin.jar"), report);

        assertTrue(json.contains("\"name\": \"Test \\\"Plugin\\\"\""));
        assertTrue(json.contains("\"version\": \"1.0\\\\release\""));
        assertTrue(json.contains("Archive is readable.\\nNext line."));
        assertTrue(json.contains("Class\\tfound."));
    }

    @Test
    void sharesSeverityCountsForTargetJavaFailureAndOptionalApiVersionNotice() {
        PluginDescriptor descriptor = new PluginDescriptor(
                "TestPlugin", "1.0", "example.Main", null,
                List.of(), List.of(), List.of());
        PluginValidationReport report = new PluginValidationReport(
                new JarValidationResult(true, "Readable."),
                new PluginYmlResult(true, descriptor, List.of()),
                new MainClassResult(true, "example/Main.class", "Found."),
                new BytecodeVersionResult(true, 65, "21", 17, false,
                        "Bytecode is readable.", "Requires Java 21; target is Java 17."));

        var summary = io.github.semih71oo.craftgate.validation.SeveritySummary.from(report);
        String json = JsonReportWriter.toJson(Path.of("plugin.jar"), report);

        assertTrue(summary.critical() == 0);
        assertTrue(summary.warning() == 1);
        assertTrue(summary.info() == 5);
        assertTrue(json.contains("\"critical\": 0"));
        assertTrue(json.contains("\"warning\": 1"));
        assertTrue(json.contains("\"info\": 5"));
    }

    @Test
    void includesTargetCompatibilityCheckWithoutBreakingJsonArrayStructure() {
        PluginValidationReport report = new PluginValidationReport(
                new JarValidationResult(true, "Readable."),
                new PluginYmlResult(false, null, List.of("Missing metadata.")),
                new MainClassResult(false, null, "Main class missing."),
                new BytecodeVersionResult(true, 65, "21", 17, false,
                        "Bytecode is readable.", "Requires Java 21; target is Java 17."));

        String json = JsonReportWriter.toJson(Path.of("plugin.jar"), report);

        assertTrue(json.contains("\"id\": \"target_java_compatibility\""));
        assertTrue(json.contains("\"status\": \"FAIL\""));
        assertTrue(json.contains("\"limitations\": ["));
    }

    @Test
    void putsFieldSpecificPluginMetadataGuidanceInJsonRemediation() {
        PluginValidationReport report = new PluginValidationReport(
                new JarValidationResult(true, "Readable."),
                new PluginYmlResult(false, null,
                        List.of("Missing required field 'version'. Set version to a non-empty plugin version.")),
                new MainClassResult(false, null, "Main class check skipped."),
                new BytecodeVersionResult(true, 65, "21", null, null,
                        "Bytecode is readable.", null));

        String json = JsonReportWriter.toJson(Path.of("plugin.jar"), report);

        assertTrue(json.contains("One or more required plugin.yml fields are missing or invalid."));
        assertTrue(json.contains("Set version to a non-empty plugin version."));
        assertTrue(json.contains("\"remediation\":"));
    }

    @Test
    void includesNonFatalPluginMetadataWarningsInJson() {
        PluginDescriptor descriptor = new PluginDescriptor(
                "LuckPerms", "5.5.95", "net.luckperms.platform.bukkit.LPBukkitPlugin", "1.13",
                List.of(), List.of(), List.of());
        PluginValidationReport report = new PluginValidationReport(
                new JarValidationResult(true, "Readable."),
                new PluginYmlResult(true, descriptor, List.of(), "plugin.yml",
                        List.of("Unquoted numeric api-version is accepted for compatibility, but should be quoted to preserve the intended version.")),
                new MainClassResult(true, "net/luckperms/platform/bukkit/LPBukkitPlugin.class", "Found."),
                new BytecodeVersionResult(true, 65, "21", null, null, "Readable.", null));

        String json = JsonReportWriter.toJson(Path.of("plugin.jar"), report);

        assertTrue(json.contains("\"warnings\": ["));
        assertTrue(json.contains("should be quoted"));
        assertTrue(json.contains("\"result\": \"PASS\""));
    }

    @Test
    void marksIncompleteSecurityScanAsInconclusiveWarningInJson() {
        var scan = new io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult(
                io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult.Status.INCONCLUSIVE,
                2,
                List.of(),
                "A class file could not be parsed safely.");
        PluginValidationReport report = new PluginValidationReport(
                new JarValidationResult(true, "Readable."),
                new PluginYmlResult(true, new PluginDescriptor(
                        "TestPlugin", "1.0", "example.Main", "1.20",
                        List.of(), List.of(), List.of()), List.of()),
                new MainClassResult(true, "example/Main.class", "Found."),
                new BytecodeVersionResult(true, 65, "21", null, null, "Readable.", null),
                scan);

        String json = JsonReportWriter.toJson(Path.of("plugin.jar"), report);

        assertTrue(json.contains("\"securityReviewStatus\": \"INCONCLUSIVE\""));
        assertTrue(json.contains("\"id\": \"suspicious_api_references\""));
        assertTrue(json.contains("\"status\": \"INCONCLUSIVE\""));
        assertTrue(json.contains("\"severity\": \"WARNING\""));
        assertTrue(json.contains("\"result\": \"FAIL\""));
    }

    @Test
    void reportsMediumScannerFindingsConsistentlyInJson() {
        PluginDescriptor descriptor = new PluginDescriptor(
                "TestPlugin", "1.0", "example.Main", "1.20",
                List.of(), List.of(), List.of());
        var scan = new io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult(
                io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult.Status.SUSPICIOUS,
                0,
                List.of(new io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult.Finding(
                        "SUSPICIOUS_FILE_TYPE", "Executable or nested payload", "payload/installer.exe",
                        ".exe", "The archive contains an executable file.", 
                        io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult.Severity.MEDIUM)),
                "Medium- or high-severity indicators were found and need manual review.");
        PluginValidationReport report = new PluginValidationReport(
                new JarValidationResult(true, "Readable."),
                new PluginYmlResult(true, descriptor, List.of()),
                new MainClassResult(true, "example/Main.class", "Found."),
                new BytecodeVersionResult(true, 65, "21", null, null, "Readable.", null),
                scan);

        String json = JsonReportWriter.toJson(Path.of("plugin.jar"), report);

        assertTrue(json.contains("\"status\": \"SUSPICIOUS\""));
        assertTrue(json.contains("\"result\": \"REVIEW\""));
        assertTrue(json.contains("\"severity\": \"MEDIUM\""));
        assertTrue(json.contains("\"ruleId\": \"SUSPICIOUS_FILE_TYPE\""));
    }

    @Test
    void includesSuspiciousApiFindingsInSecurityReviewJson() {
        PluginDescriptor descriptor = new PluginDescriptor(
                "TestPlugin", "1.0", "example.Main", "1.20",
                List.of(), List.of(), List.of());
        var scan = new io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult(
                io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult.Status.SUSPICIOUS,
                3,
                List.of(new io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult.Finding(
                        "PROCESS_EXECUTION", "Process execution", "example/Main.class",
                        "java/lang/Runtime + exec", "The class references process execution APIs.",
                        io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult.Severity.HIGH)),
                "Potentially sensitive API references were found and need manual review.");
        PluginValidationReport report = new PluginValidationReport(
                new JarValidationResult(true, "Readable."),
                new PluginYmlResult(true, descriptor, List.of()),
                new MainClassResult(true, "example/Main.class", "Found."),
                new BytecodeVersionResult(true, 65, "21", null, null, "Readable.", null),
                scan);

        String json = JsonReportWriter.toJson(Path.of("plugin.jar"), report);

        assertTrue(json.contains("\"securityReviewStatus\": \"SUSPICIOUS\""));
        assertTrue(json.contains("\"id\": \"suspicious_api_references\""));
        assertTrue(json.contains("\"status\": \"REVIEW\""));
        assertTrue(json.contains("\"ruleId\": \"PROCESS_EXECUTION\""));
        assertTrue(json.contains("\"severity\": \"HIGH\""));
        assertTrue(json.contains("\"classEntry\": \"example/Main.class\""));
        assertTrue(json.contains("\"securityScan\": {"));
        assertTrue(json.contains("not proof of safety"));
    }


    @Test
    void doesNotReportPassWhenLegacyReportSkippedTheSecurityScan() {
        PluginDescriptor descriptor = new PluginDescriptor(
                "LegacyPlugin", "1.0", "example.Main", "1.20",
                List.of(), List.of(), List.of());
        PluginValidationReport report = new PluginValidationReport(
                new JarValidationResult(true, "Readable."),
                new PluginYmlResult(true, descriptor, List.of()),
                new MainClassResult(true, "example/Main.class", "Found."),
                new BytecodeVersionResult(true, 65, "21", null, null, "Readable.", null));

        String json = JsonReportWriter.toJson(Path.of("plugin.jar"), report);

        assertTrue(json.contains("\\"securityReviewStatus\\": \\"SKIPPED\\""));
        assertTrue(json.contains("\\"result\\": \\"REVIEW\\""));
        assertTrue(!json.contains("\\"result\\": \\"PASS\\""));
    }

}
