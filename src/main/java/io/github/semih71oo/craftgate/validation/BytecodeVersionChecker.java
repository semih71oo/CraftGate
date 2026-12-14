package io.github.semih71oo.craftgate.validation;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Reads the class-file header of the declared main class without loading it.
 */
public final class BytecodeVersionChecker {

    private static final int CLASS_FILE_HEADER_LENGTH = 8;

    private BytecodeVersionChecker() {
    }

    public static BytecodeVersionResult check(Path jarPath, MainClassResult mainClass) {
        if (jarPath == null || !Files.isRegularFile(jarPath)) {
            return BytecodeVersionResult.skipped(
                    "The JAR file path is missing or is not a regular file.");
        }

        if (mainClass == null || !mainClass.found() || mainClass.classEntry() == null) {
            return BytecodeVersionResult.skipped(
                    "A valid declared main class is required for this check.");
        }

        try (JarFile jarFile = new JarFile(jarPath.toFile(), false)) {
            JarEntry entry = jarFile.getJarEntry(mainClass.classEntry());
            if (entry == null || entry.isDirectory()) {
                return BytecodeVersionResult.skipped(
                        "The declared main class entry is unavailable.");
            }

            try (InputStream input = jarFile.getInputStream(entry)) {
                byte[] header = input.readNBytes(CLASS_FILE_HEADER_LENGTH);
                if (header.length != CLASS_FILE_HEADER_LENGTH) {
                    return BytecodeVersionResult.skipped(
                            "The declared main class is too short to contain a complete class-file header.");
                }

                if ((header[0] & 0xFF) != 0xCA
                        || (header[1] & 0xFF) != 0xFE
                        || (header[2] & 0xFF) != 0xBA
                        || (header[3] & 0xFF) != 0xBE) {
                    return BytecodeVersionResult.skipped(
                            "The declared main class does not have a valid Java class-file magic number.");
                }

                int minor = unsignedShort(header, 4);
                int major = unsignedShort(header, 6);
                if (major < 45) {
                    return BytecodeVersionResult.skipped(
                            "The declared main class uses an unsupported class-file version: " + major + ".");
                }

                String javaVersion = toJavaVersion(major);
                String previewNote = minor == 0xFFFF
                        ? " The class uses preview features."
                        : "";

                return new BytecodeVersionResult(
                        true,
                        major,
                        javaVersion,
                        "The declared main class targets " + javaVersion
                                + " bytecode (class-file major version " + major + ")."
                                + previewNote);
            }
        } catch (IOException | SecurityException exception) {
            return BytecodeVersionResult.skipped(
                    "The declared main class bytecode could not be read.");
        }
    }

    private static int unsignedShort(byte[] bytes, int offset) {
        return ((bytes[offset] & 0xFF) << 8) | (bytes[offset + 1] & 0xFF);
    }

    private static String toJavaVersion(int major) {
        if (major <= 48) {
            return "Java 1." + (major - 44);
        }
        return "Java " + (major - 44);
    }
}
