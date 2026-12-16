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

    private static final int MAX_ENTRIES = 50_000;
    static final long MAX_ARCHIVE_BYTES = 512L * 1024 * 1024;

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
        JarValidationResult sizeResult = checkArchiveFileSize(path, MAX_ARCHIVE_BYTES);
        if (sizeResult != null) return sizeResult;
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
                return validate(path, ArchiveInspection.inspect(jarFile, maxEntries));
            }
        } catch (IOException | SecurityException exception) {
            return unreadableResult();
        }
    }

    static JarValidationResult validate(Path path, JarFile jarFile) {
        return validate(path, ArchiveInspection.inspect(jarFile));
    }

    static JarValidationResult validate(Path path, ArchiveInspection inspection) {
        if (path == null || !Files.isRegularFile(path)) {
            return new JarValidationResult(false,
                    "The path is not a regular file. Check that you selected an existing plugin .jar file, not a folder.");
        }
        try {
            if (Files.size(path) == 0) {
                return new JarValidationResult(false,
                        "The file is empty. Rebuild or download the plugin JAR, then scan the new file.");
            }
            return inspection.result();
        } catch (IOException | SecurityException exception) {
            return unreadableResult();
        }
    }


    static JarValidationResult checkArchiveFileSize(Path path, long maxBytes) {
        if (maxBytes < 1) {
            throw new IllegalArgumentException("The maximum archive size must be positive.");
        }
        if (path == null || !Files.isRegularFile(path)) {
            return null;
        }
        try {
            long size = Files.size(path);
            if (size > maxBytes) {
                return new JarValidationResult(false,
                        "The JAR archive exceeds the configured compressed file-size limit. Use a smaller, trusted plugin JAR.");
            }
            return null;
        } catch (IOException | SecurityException exception) {
            return unreadableResult();
        }
    }

    static JarValidationResult unreadableResult() {
        return new JarValidationResult(false,
                "The file could not be read as a valid JAR archive. Check that the file is a complete, uncorrupted plugin JAR and that you have permission to read it.");
    }
}
