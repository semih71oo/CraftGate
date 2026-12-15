package io.github.semih71oo.craftgate.validation;

import java.nio.file.Path;
import java.util.List;

/**
 * Runs the read-only validation checks for a Paper plugin JAR.
 *
 * No classes from the inspected JAR are loaded or executed.
 */
public final class PluginValidator {

    private PluginValidator() {
    }

    public static PluginValidationReport validate(Path path) {
        return validate(path, null);
    }

    public static PluginValidationReport validate(Path path, Integer targetJavaVersion) {
        JarValidationResult jarResult = JarValidator.validate(path);

        if (!jarResult.readable()) {
            return new PluginValidationReport(
                    jarResult,
                    new PluginYmlResult(false, null, List.of("Skipped because the JAR archive is not readable.")),
                    new MainClassResult(false, null, "Skipped because the JAR archive is not readable."),
                    BytecodeVersionResult.skipped("Skipped because the JAR archive is not readable."),
                    SuspiciousApiScanResult.skipped("Skipped because the JAR archive is not readable."));
        }

        SuspiciousApiScanResult suspiciousApiScan = SuspiciousApiScanner.scan(path);
        PluginYmlResult pluginYmlResult = PluginYmlReader.read(path);
        if (!pluginYmlResult.valid()) {
            return new PluginValidationReport(
                    jarResult,
                    pluginYmlResult,
                    new MainClassResult(false, null, "Skipped because plugin.yml metadata is not valid."),
                    BytecodeVersionResult.skipped("Skipped because plugin.yml metadata is not valid."),
                    suspiciousApiScan);
        }

        MainClassResult mainClassResult = MainClassChecker.check(path, pluginYmlResult.descriptor());
        BytecodeVersionResult bytecodeVersionResult =
                BytecodeVersionChecker.check(path, mainClassResult, targetJavaVersion);

        return new PluginValidationReport(
                jarResult, pluginYmlResult, mainClassResult, bytecodeVersionResult, suspiciousApiScan);
    }
}
