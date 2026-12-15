package io.github.semih71oo.craftgate.validation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Performs a basic, read-only check that a file is a readable JAR archive.
 *
 * This class never loads or executes classes from the inspected archive.
 */
public final class JarValidator {

    private static final int MAX_ENTRIES = 50_000;

    private JarValidator() {
    }

    /**
     * Checks whether the given path points to a readable JAR archive.
     *
     * @param path path to inspect
     * @return the validation result
     */
    public static JarValidationResult validate(Path path) {
        return validate(path, MAX_ENTRIES);
    }

    static JarValidationResult validate(Path path, int maxEntries) {
        if (maxEntries < 1) {
            throw new IllegalArgumentException("The maximum entry count must be positive.");
        }
        if (path == null) {
            return new JarValidationResult(false,
                    "No file path was provided. Select the plugin .jar file you want to inspect.");
        }
        if (!Files.isRegularFile(path)) {
            return new JarValidationResult(false,
                    "The path is not a regular file. Check that you selected an existing plugin .jar file, not a folder.");
        }
        try {
            if (Files.size(path) == 0) {
                return new JarValidationResult(false,
                        "The file is empty. Rebuild or download the plugin JAR, then scan the new file.");
            }
            try (JarFile jarFile = new JarFile(path.toFile(), false)) {
                return validate(path, jarFile, maxEntries);
            }
        } catch (IOException | SecurityException exception) {
            return unreadableResult();
        }
    }

    static JarValidationResult validate(Path path, JarFile jarFile) {
        return validate(path, jarFile, MAX_ENTRIES);
    }

    private static JarValidationResult validate(Path path, JarFile jarFile, int maxEntries) {
        if (path == null || !Files.isRegularFile(path)) {
            return new JarValidationResult(false,
                    "The path is not a regular file. Check that you selected an existing plugin .jar file, not a folder.");
        }
        try {
            if (Files.size(path) == 0) {
                return new JarValidationResult(false,
                        "The file is empty. Rebuild or download the plugin JAR, then scan the new file.");
            }
            // Listing archive metadata does not load or execute plugin classes.
            var entries = jarFile.entries();
            Set<String> entryNames = new HashSet<>();
            int entryCount = 0;
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (++entryCount > maxEntries) {
                    return new JarValidationResult(false,
                            "The archive contains too many entries to inspect safely. Rebuild the plugin JAR with fewer files.");
                }
                if (!entryNames.add(entry.getName())) {
                    return new JarValidationResult(false,
                            "The archive contains duplicate entry names. Rebuild the plugin JAR without duplicate files.");
                }
            }
            return new JarValidationResult(true, "The JAR archive can be read.");
        } catch (IOException | SecurityException exception) {
            return unreadableResult();
        }
    }

    static JarValidationResult unreadableResult() {
        return new JarValidationResult(false,
                "The file could not be read as a valid JAR archive. Check that the file is a complete, uncorrupted plugin JAR and that you have permission to read it.");
    }
}
