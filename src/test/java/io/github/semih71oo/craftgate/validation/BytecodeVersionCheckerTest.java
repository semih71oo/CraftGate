package io.github.semih71oo.craftgate.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BytecodeVersionCheckerTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void reportsHighestVersionAcrossRootClassFiles() throws IOException {
        Path jar = temporaryDirectory.resolve("multiple-classes.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            addEntry(output, "com/example/Main.class", classHeader(65));
            addEntry(output, "com/example/Helper.class", classHeader(66));
        }

        MainClassResult mainClass = validMainClass();
        BytecodeVersionResult result = BytecodeVersionChecker.check(jar, mainClass);

        assertTrue(result.readable());
        assertEquals(66, result.classFileMajorVersion());
        assertEquals("Java 22", result.javaVersion());
        assertTrue(result.message().contains("Helper.class"));
    }

    @Test
    void ignoresMultiReleaseVersionedClassesWhenFindingBaseCompatibility() throws IOException {
        Path jar = temporaryDirectory.resolve("multi-release.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            addEntry(output, "com/example/Main.class", classHeader(65));
            addEntry(output, "META-INF/versions/22/com/example/Main.class", classHeader(66));
        }

        BytecodeVersionResult result = BytecodeVersionChecker.check(jar, validMainClass());

        assertTrue(result.readable());
        assertEquals(65, result.classFileMajorVersion());
        assertEquals("Java 21", result.javaVersion());
    }

    @Test
    void rejectsMalformedClassFileFoundInArchive() throws IOException {
        Path jar = temporaryDirectory.resolve("malformed-class.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            addEntry(output, "com/example/Main.class", classHeader(65));
            addEntry(output, "com/example/Broken.class", new byte[]{0x01, 0x02});
        }

        BytecodeVersionResult result = BytecodeVersionChecker.check(jar, validMainClass());

        assertFalse(result.readable());
        assertTrue(result.message().contains("Broken.class"));
        assertTrue(result.message().contains("Rebuild the plugin"));
    }

    @Test
    void acceptsPluginWhenBytecodeMatchesTargetJava() throws IOException {
        Path jar = temporaryDirectory.resolve("java-21.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            addEntry(output, "com/example/Main.class", classHeader(65));
        }

        BytecodeVersionResult result = BytecodeVersionChecker.check(jar, validMainClass(), 21);

        assertTrue(result.readable());
        assertEquals(Boolean.TRUE, result.compatibleWithTarget());
        assertTrue(result.targetCompatibilityMessage().contains("compatible"));
    }

    @Test
    void rejectsPluginWhenBytecodeIsNewerThanTargetJava() throws IOException {
        Path jar = temporaryDirectory.resolve("java-22.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            addEntry(output, "com/example/Main.class", classHeader(66));
        }

        BytecodeVersionResult result = BytecodeVersionChecker.check(jar, validMainClass(), 21);

        assertTrue(result.readable());
        assertEquals(Boolean.FALSE, result.compatibleWithTarget());
        assertTrue(result.targetCompatibilityMessage().contains("requires Java 22"));
    }

    private MainClassResult validMainClass() {
        return new MainClassResult(true, "com/example/Main.class", "Main class exists.");
    }

    private void addEntry(JarOutputStream output, String name, byte[] content) throws IOException {
        output.putNextEntry(new JarEntry(name));
        output.write(content);
        output.closeEntry();
    }

    private byte[] classHeader(int majorVersion) {
        return new byte[]{
                (byte) 0xCA, (byte) 0xFE, (byte) 0xBA, (byte) 0xBE,
                0x00, 0x00,
                (byte) ((majorVersion >>> 8) & 0xFF),
                (byte) (majorVersion & 0xFF)
        };
    }
}
