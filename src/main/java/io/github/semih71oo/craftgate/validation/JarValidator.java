package io.github.semih71oo.craftgate.validation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarFile;

/**
 * Performs a basic, read-only check that a file is a readable JAR archive.
 *
 * This class never loads or executes classes from the inspected archive.
 */
public final class JarValidator {

    private JarValidator() {
    }

    /**
     * Checks whether the given path points to a readable JAR archive.
     *
     * @param path path to inspect
     * @return the validation result
     */
    public static JarValidationResult validate(Path path) {
        if (path == null) {
            return new JarValidationResult(false, "No file path was provided.");
        }

        if (!Files.isRegularFile(path)) {
            return new JarValidationResult(false, "The path is not a regular file.");
        }

        try {
            if (Files.size(path) == 0) {
                return new JarValidationResult(false, "The file is empty.");
            }

            try (JarFile jarFile = new JarFile(path.toFile())) {
                // Listing archive metadata does not load or execute plugin classes.
                var entries = jarFile.entries();
                while (entries.hasMoreElements()) {
                    entries.nextElement();
                }
            }

            return new JarValidationResult(true, "The JAR archive can be read.");
        } catch (IOException | SecurityException exception) {
            return new JarValidationResult(false, "The file could not be read as a valid JAR archive.");
        }
    }
}
