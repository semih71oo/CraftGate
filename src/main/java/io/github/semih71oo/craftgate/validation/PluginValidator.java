package io.github.semih71oo.craftgate.validation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarFile;

/**
 * Runs the read-only validation checks for a Paper plugin JAR.
 *
 * The archive is opened once and its entry metadata is enumerated once into
 * an immutable snapshot shared by the individual checks. No classes from the
 * inspected JAR are loaded or executed.
 */
public final class PluginValidator {

    private PluginValidator() {
    }

    public static PluginValidationReport validate(Path path) {
        return validate(path, null);
    }

    public static PluginValidationReport validate(Path path, Integer targetJavaVersion) {
        if (path == null || !Files.isRegularFile(path)) {
            return skipped(JarValidator.validate(path));
        }

        JarValidationResult sizeResult = JarValidator.checkArchiveFileSize(path, JarValidator.MAX_ARCHIVE_BYTES);
        if (sizeResult != null) return skipped(sizeResult);

        try (JarFile jarFile = new JarFile(path.toFile(), false)) {
            ArchiveInspection inspection = ArchiveInspection.inspect(jarFile);
            JarValidationResult jarResult = JarValidator.validate(path, inspection);
            if (!jarResult.readable()) {
                return skipped(jarResult);
            }

            SuspiciousApiScanResult suspiciousApiScan = SuspiciousApiScanner.scan(inspection, jarFile);
            PluginYmlResult pluginYmlResult = PluginYmlReader.read(inspection, jarFile);
            if (!pluginYmlResult.valid()) {
                return new PluginValidationReport(
                        jarResult,
                        pluginYmlResult,
                        new MainClassResult(false, null, "Skipped because plugin.yml metadata is not valid."),
                        BytecodeVersionResult.skipped("Skipped because plugin.yml metadata is not valid."),
                        suspiciousApiScan);
            }

            MainClassResult mainClassResult = MainClassChecker.check(inspection, pluginYmlResult.descriptor());
            BytecodeVersionResult bytecodeVersionResult =
                    BytecodeVersionChecker.check(inspection, jarFile, mainClassResult, targetJavaVersion);

            return new PluginValidationReport(
                    jarResult, pluginYmlResult, mainClassResult, bytecodeVersionResult, suspiciousApiScan);
        } catch (IOException | SecurityException exception) {
            return skipped(JarValidator.unreadableResult());
        }
    }

    private static PluginValidationReport skipped(JarValidationResult jarResult) {
        String message = "Skipped because the JAR archive is not readable.";
        return new PluginValidationReport(
                jarResult,
                new PluginYmlResult(false, null, List.of(message)),
                new MainClassResult(false, null, message),
                BytecodeVersionResult.skipped(message),
                SuspiciousApiScanResult.skipped(message));
    }
}
