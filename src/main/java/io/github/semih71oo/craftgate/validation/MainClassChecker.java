package io.github.semih71oo.craftgate.validation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Checks for the class file named by plugin.yml without loading or executing it.
 */
public final class MainClassChecker {

    private MainClassChecker() {
    }

    public static MainClassResult check(Path jarPath, PluginDescriptor descriptor) {
        if (jarPath == null || !Files.isRegularFile(jarPath)) {
            return new MainClassResult(false, null,
                    "The JAR file path is missing or is not a regular file. Select an existing plugin .jar file.");
        }
        try (JarFile jarFile = new JarFile(jarPath.toFile(), false)) {
            return check(jarFile, descriptor);
        } catch (IOException | SecurityException exception) {
            return new MainClassResult(false, null,
                    "The JAR could not be read while checking the main class. Verify that the archive is complete and readable.");
        }
    }

    static MainClassResult check(JarFile jarFile, PluginDescriptor descriptor) {
        return check(ArchiveInspection.inspect(jarFile), descriptor);
    }

    static MainClassResult check(ArchiveInspection inspection, PluginDescriptor descriptor) {
        if (!inspection.result().readable()) {
            return new MainClassResult(false, null, "The JAR archive is not readable.");
        }
        if (descriptor == null || descriptor.main() == null || descriptor.main().isBlank()) {
            return new MainClassResult(false, null,
                    "A valid " + descriptor.metadataFile() + " main field is required for this check. Add the fully qualified main class name to " + descriptor.metadataFile() + ".");
        }

        String classEntry = toClassEntry(descriptor.main());
        if (classEntry == null) {
            return new MainClassResult(false, null,
                    "The plugin.yml main field is not a valid fully qualified class name. Use a Java class name such as com.example.MyPlugin, without .class or a file path.");
        }

        try {
            JarEntry entry = inspection.entries().stream()
                    .filter(candidate -> candidate.getName().equals(classEntry))
                    .findFirst().orElse(null);
            if (entry == null || entry.isDirectory()) {
                return new MainClassResult(false, classEntry,
                        "The declared main class was not found in the JAR: " + classEntry
                                + ". Check that the package and class name in plugin.yml match the compiled class included in the JAR.");
            }
            return new MainClassResult(true, classEntry,
                    "The declared main class exists in the JAR.");
        } catch (SecurityException exception) {
            return new MainClassResult(false, classEntry,
                    "The JAR could not be read while checking the main class. Verify that the archive is complete and readable.");
        }
    }

    private static String toClassEntry(String className) {
        String[] parts = className.split("\\.", -1);
        if (parts.length < 2) {
            return null;
        }

        for (String part : parts) {
            if (!isValidIdentifier(part)) {
                return null;
            }
        }

        return className.replace('.', '/') + ".class";
    }

    private static boolean isValidIdentifier(String value) {
        if (value.isEmpty() || !Character.isJavaIdentifierStart(value.charAt(0))) {
            return false;
        }

        for (int index = 1; index < value.length(); index++) {
            if (!Character.isJavaIdentifierPart(value.charAt(index))) {
                return false;
            }
        }

        return true;
    }
}
