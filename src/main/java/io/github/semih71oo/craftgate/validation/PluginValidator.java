package io.github.semih71oo.craftgate.validation;

import java.nio.file.Path;
import java.util.List;

/**
 * Runs the initial read-only validation checks for a Paper plugin JAR.
 *
 * No classes from the inspected JAR are loaded or executed.
 */
public final class PluginValidator {

    private PluginValidator() {
    }

    public static PluginValidationReport validate(Path path) {
        JarValidationResult jarResult = JarValidator.validate(path);

        if (!jarResult.readable()) {
            return new PluginValidationReport(
                    jarResult,
                    new PluginYmlResult(false, null, List.of("Skipped because the JAR archive is not readable.")),
                    new MainClassResult(false, null, "Skipped because the JAR archive is not readable."));
        }

        PluginYmlResult pluginYmlResult = PluginYmlReader.read(path);
        if (!pluginYmlResult.valid()) {
            return new PluginValidationReport(
                    jarResult,
                    pluginYmlResult,
                    new MainClassResult(false, null, "Skipped because plugin.yml metadata is not valid."));
        }

        MainClassResult mainClassResult = MainClassChecker.check(path, pluginYmlResult.descriptor());
        return new PluginValidationReport(jarResult, pluginYmlResult, mainClassResult);
    }
}
