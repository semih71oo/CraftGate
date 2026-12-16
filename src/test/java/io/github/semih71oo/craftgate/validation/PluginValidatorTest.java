package io.github.semih71oo.craftgate.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PluginValidatorTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void acceptsPluginWithValidMetadataMainClassAndBytecodeHeader() throws IOException {
        Path jar = createPluginJar(
                "name: ExamplePlugin\nversion: 1.0.0\nmain: com.example.PluginMain\n",
                "com/example/PluginMain.class",
                classHeader(65));

        PluginValidationReport report = PluginValidator.validate(jar);

        assertTrue(report.jar().readable());
        assertTrue(report.pluginYml().valid());
        assertTrue(report.mainClass().found());
        assertTrue(report.bytecodeVersion().readable());
        assertEquals("Java 21", report.bytecodeVersion().javaVersion());
        assertEquals(SuspiciousApiScanResult.Status.CLEAN, report.suspiciousApiScan().status());
        assertTrue(report.valid());
    }

    @Test
    void reportsSuspiciousResourceThroughFullValidationWithoutFailingBaseChecks() throws IOException {
        Path jar = createPluginJarWithSuspiciousResource();

        PluginValidationReport report = PluginValidator.validate(jar);

        assertTrue(report.valid());
        assertEquals(SuspiciousApiScanResult.Status.SUSPICIOUS, report.suspiciousApiScan().status());
        assertTrue(report.suspiciousApiScan().findings().stream()
                .anyMatch(f -> f.ruleId().equals("SUSPICIOUS_RESOURCE_NAME")
                        && f.severity() == SuspiciousApiScanResult.Severity.MEDIUM));
    }

    @Test
    void rejectsPluginWhenDeclaredMainClassIsMissing() throws IOException {
        Path jar = createPluginJar(
                "name: ExamplePlugin\nversion: 1.0.0\nmain: com.example.PluginMain\n",
                "com/example/Other.class",
                classHeader(65));

        PluginValidationReport report = PluginValidator.validate(jar);

        assertTrue(report.jar().readable());
        assertTrue(report.pluginYml().valid());
        assertFalse(report.mainClass().found());
        assertFalse(report.bytecodeVersion().readable());
        assertFalse(report.valid());
    }

    @Test
    void rejectsPluginWhenMainClassHasInvalidBytecodeHeader() throws IOException {
        Path jar = createPluginJar(
                "name: ExamplePlugin\nversion: 1.0.0\nmain: com.example.PluginMain\n",
                "com/example/PluginMain.class",
                new byte[]{0x01, 0x02, 0x03});

        PluginValidationReport report = PluginValidator.validate(jar);

        assertTrue(report.mainClass().found());
        assertFalse(report.bytecodeVersion().readable());
        assertFalse(report.valid());
    }

    @Test
    void rejectsUnreadableArchive() throws IOException {
        Path jar = temporaryDirectory.resolve("not-a-jar.jar");
        Files.writeString(jar, "not a jar");

        PluginValidationReport report = PluginValidator.validate(jar);

        assertFalse(report.jar().readable());
        assertFalse(report.bytecodeVersion().readable());
        assertEquals(SuspiciousApiScanResult.Status.SKIPPED, report.suspiciousApiScan().status());
        assertFalse(report.valid());
    }

    @Test
    void validatesPaperNativeOnlyJarWithoutRequiringPluginYml() throws IOException {
        Path jar = temporaryDirectory.resolve("paper-native-only.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("paper-plugin.yml"));
            output.write(("name: NativePaperPlugin\nversion: '1.0'\nmain: com.example.NativeMain\n"
                    + "dependencies:\n  server:\n    Metrics:\n      required: false\n")
                    .getBytes(StandardCharsets.UTF_8));
            output.closeEntry();
            output.putNextEntry(new JarEntry("com/example/NativeMain.class"));
            output.write(classHeader(65));
            output.closeEntry();
        }

        PluginValidationReport report = PluginValidator.validate(jar, 21);

        assertTrue(report.jar().readable());
        assertTrue(report.pluginYml().valid(), String.join("; ", report.pluginYml().errors()));
        assertEquals("paper-plugin.yml", report.pluginYml().metadataFile());
        assertTrue(report.mainClass().found(), report.mainClass().message());
        assertTrue(report.bytecodeVersion().readable(), report.bytecodeVersion().message());
        assertTrue(report.valid());
    }

    private Path createPluginJarWithSuspiciousResource() throws IOException {
        Path jar = temporaryDirectory.resolve("plugin-suspicious-" + System.nanoTime() + ".jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("plugin.yml"));
            output.write(("name: ExamplePlugin\nversion: 1.0.0\nmain: com.example.PluginMain\n")
                    .getBytes(StandardCharsets.UTF_8));
            output.closeEntry();

            output.putNextEntry(new JarEntry("com/example/PluginMain.class"));
            output.write(classHeader(65));
            output.closeEntry();

            output.putNextEntry(new JarEntry("assets/backdoor.dat"));
            output.write(new byte[]{1, 2, 3});
            output.closeEntry();
        }
        return jar;
    }

    private Path createPluginJar(String pluginYml, String classEntry, byte[] classBytes) throws IOException {
        Path jar = temporaryDirectory.resolve("plugin-" + System.nanoTime() + ".jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("plugin.yml"));
            output.write(pluginYml.getBytes(StandardCharsets.UTF_8));
            output.closeEntry();

            output.putNextEntry(new JarEntry(classEntry));
            output.write(classBytes);
            output.closeEntry();
        }
        return jar;
    }

    private byte[] classHeader(int majorVersion) {
        return new byte[]{
                (byte) 0xCA, (byte) 0xFE, (byte) 0xBA, (byte) 0xBE,
                0x00, 0x00,
                (byte) ((majorVersion >>> 8) & 0xFF),
                (byte) (majorVersion & 0xFF),
                0x00, 0x01
        };
    }
}
