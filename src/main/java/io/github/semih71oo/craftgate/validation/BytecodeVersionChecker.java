package io.github.semih71oo.craftgate.validation;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Inspects class-file headers in a plugin archive without loading classes.
 */
public final class BytecodeVersionChecker {

    private static final int CLASS_FILE_HEADER_LENGTH = 8;
    private static final String MULTI_RELEASE_PREFIX = "META-INF/versions/";

    private BytecodeVersionChecker() {
    }

    public static BytecodeVersionResult check(Path jarPath, MainClassResult mainClass) {
        return check(jarPath, mainClass, null);
    }

    public static BytecodeVersionResult check(
            Path jarPath, MainClassResult mainClass, Integer targetJavaVersion) {
        if (targetJavaVersion != null && (targetJavaVersion < 8 || targetJavaVersion > 99)) {
            return BytecodeVersionResult.skipped(
                    "Target Java version must be between 8 and 99. Choose the Java version used by the server you are targeting.");
        }
        if (jarPath == null || !Files.isRegularFile(jarPath)) {
            return BytecodeVersionResult.skipped(
                    "The JAR file path is missing or is not a regular file. Select an existing plugin .jar file.");
        }
        if (mainClass == null || !mainClass.found() || mainClass.classEntry() == null) {
            return BytecodeVersionResult.skipped(
                    "A valid declared main class is required for this check. Fix the plugin.yml main-class finding first.");
        }
        try (JarFile jarFile = new JarFile(jarPath.toFile(), false)) {
            return check(jarFile, mainClass, targetJavaVersion);
        } catch (IOException | SecurityException exception) {
            return BytecodeVersionResult.skipped(
                    "Class-file bytecode could not be read from the plugin JAR. Verify that the archive is complete and readable.");
        }
    }

    static BytecodeVersionResult check(
            JarFile jarFile, MainClassResult mainClass, Integer targetJavaVersion) {
        return check(ArchiveInspection.inspect(jarFile), jarFile, mainClass, targetJavaVersion);
    }

    static BytecodeVersionResult check(
            ArchiveInspection inspection, JarFile jarFile,
            MainClassResult mainClass, Integer targetJavaVersion) {
        if (!inspection.result().readable()) {
            return BytecodeVersionResult.skipped("The JAR archive is not readable.");
        }
        if (targetJavaVersion != null && (targetJavaVersion < 8 || targetJavaVersion > 99)) {
            return BytecodeVersionResult.skipped(
                    "Target Java version must be between 8 and 99. Choose the Java version used by the server you are targeting.");
        }
        if (mainClass == null || !mainClass.found() || mainClass.classEntry() == null) {
            return BytecodeVersionResult.skipped(
                    "A valid declared main class is required for this check. Fix the plugin.yml main-class finding first.");
        }

        try {
            int highestMajor = -1;
            String highestClass = null;
            int previewMajor = -1;
            String previewClass = null;
            boolean conflictingPreviewVersions = false;
            for (JarEntry entry : inspection.entries()) {
                String name = entry.getName();
                if (entry.isDirectory()
                        || !name.endsWith(".class")
                        || name.startsWith(MULTI_RELEASE_PREFIX)) {
                    continue;
                }

                try (InputStream input = jarFile.getInputStream(entry)) {
                    byte[] header = input.readNBytes(CLASS_FILE_HEADER_LENGTH);
                    if (!hasValidHeader(header)) {
                        return BytecodeVersionResult.skipped(
                                "Invalid or incomplete Java class-file header found in " + name
                                        + ". Rebuild the plugin and check that this JAR entry is a valid compiled .class file.");
                    }
                    int minor = unsignedShort(header, 4);
                    int major = unsignedShort(header, 6);
                    if (major >= 56 && minor != 0 && minor != 0xFFFF) {
                        return BytecodeVersionResult.skipped(
                                "Invalid class-file minor version " + minor + " found in " + name
                                        + ". For Java 12 and newer, the minor version must be 0 or 65535.");
                    }
                    if (major >= 56 && minor == 0xFFFF) {
                        if (previewMajor == -1) {
                            previewMajor = major;
                            previewClass = name;
                        } else if (previewMajor != major) {
                            conflictingPreviewVersions = true;
                        }
                    }
                    if (major < 45) {
                        return BytecodeVersionResult.skipped(
                                "Unsupported class-file version " + major + " found in " + name
                                        + ". Rebuild the plugin with a supported Java compiler.");
                    }
                    if (major > highestMajor) {
                        highestMajor = major;
                        highestClass = name;
                    }
                }
            }

            if (highestMajor < 0) {
                return BytecodeVersionResult.skipped(
                        "No root-level Java class files were found in the plugin JAR. Check that you selected the built plugin JAR, not a sources or metadata-only archive.");
            }

            String javaVersion = toJavaVersion(highestMajor);
            Boolean compatible = null;
            String compatibilityMessage = null;
            String previewMessage = previewMajor == -1 ? null
                    : " Preview-feature bytecode was found in " + previewClass
                            + "; it is tied to " + toJavaVersion(previewMajor)
                            + " and requires that exact Java release with --enable-preview.";

            if (targetJavaVersion != null) {
                if (previewMajor != -1) {
                    compatible = false;
                    if (conflictingPreviewVersions) {
                        compatibilityMessage = "The plugin contains preview-feature classes from different Java releases. "
                                + "A single Java runtime cannot load all of them.";
                    } else if (targetJavaVersion != previewMajor - 44) {
                        compatibilityMessage = "Preview-feature bytecode in " + previewClass
                                + " requires exactly Java " + (previewMajor - 44)
                                + " with --enable-preview; the selected target is Java "
                                + targetJavaVersion + ".";
                    } else if (highestMajor > previewMajor) {
                        compatibilityMessage = "The plugin contains preview-feature bytecode tied to Java "
                                + (previewMajor - 44) + " and other classes requiring Java "
                                + (highestMajor - 44)
                                + ". These class versions cannot be loaded together by one Java runtime.";
                    } else {
                        compatibilityMessage = "The preview-feature class " + previewClass
                                + " requires Java " + targetJavaVersion
                                + " with --enable-preview. CraftGate cannot verify the server's JVM flags, "
                                + "so it does not mark this target as compatible by default.";
                    }
                } else {
                    compatible = highestMajor - 44 <= targetJavaVersion;
                    compatibilityMessage = compatible
                            ? "The plugin bytecode is compatible with the selected Java "
                                    + targetJavaVersion + " target."
                            : "The plugin bytecode requires Java " + (highestMajor - 44)
                                    + ", but the selected target is Java " + targetJavaVersion
                                    + ". Rebuild the plugin with the target Java version (or an older compatible release).";
                }
            }

            return new BytecodeVersionResult(
                    true, highestMajor, javaVersion, targetJavaVersion, compatible,
                    "The highest root-level class version is " + javaVersion
                            + " (class-file major version " + highestMajor
                            + "), found in " + highestClass + "."
                            + (previewMessage == null ? "" : previewMessage),
                    compatibilityMessage);
        } catch (IOException | SecurityException exception) {
            return BytecodeVersionResult.skipped(
                    "Class-file bytecode could not be read from the plugin JAR. Verify that the archive is complete and readable.");
        }
    }

    private static boolean hasValidHeader(byte[] header) {
        return header.length == CLASS_FILE_HEADER_LENGTH
                && (header[0] & 0xFF) == 0xCA
                && (header[1] & 0xFF) == 0xFE
                && (header[2] & 0xFF) == 0xBA
                && (header[3] & 0xFF) == 0xBE;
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
