package io.github.semih71oo.craftgate.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JarValidatorTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void acceptsReadableJarArchive() throws IOException {
        Path jarPath = temporaryDirectory.resolve("valid.jar");

        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jarPath))) {
            output.putNextEntry(new JarEntry("example.txt"));
            output.write("CraftGate test".getBytes());
            output.closeEntry();
        }

        JarValidationResult result = JarValidator.validate(jarPath);

        assertTrue(result.readable());
    }

    @Test
    void rejectsMalformedArchive() throws IOException {
        Path jarPath = temporaryDirectory.resolve("broken.jar");
        Files.writeString(jarPath, "This is not a JAR archive.");

        JarValidationResult result = JarValidator.validate(jarPath);

        assertFalse(result.readable());
        assertTrue(result.message().contains("complete, uncorrupted"));
    }

    @Test
    void rejectsEmptyFile() throws IOException {
        Path jarPath = temporaryDirectory.resolve("empty.jar");
        Files.createFile(jarPath);

        JarValidationResult result = JarValidator.validate(jarPath);

        assertFalse(result.readable());
        assertTrue(result.message().contains("Rebuild or download"));
    }

    @Test
    void rejectsMissingPath() {
        Path jarPath = temporaryDirectory.resolve("missing.jar");

        JarValidationResult result = JarValidator.validate(jarPath);

        assertFalse(result.readable());
    }
}
