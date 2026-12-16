package io.github.semih71oo.craftgate.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.zip.CRC32;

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
    void marksFullValidationInvalidWhenSecurityScanCannotVerifyClassEntryCrc() throws IOException {
        Path jar = createPluginJarWithCorruptedAdditionalClass();

        PluginValidationReport report = PluginValidator.validate(jar);

        assertTrue(report.jar().readable(), report.jar().message());
        assertTrue(report.pluginYml().valid(), String.join("; ", report.pluginYml().errors()));
        assertTrue(report.mainClass().found(), report.mainClass().message());
        assertTrue(report.bytecodeVersion().readable(), report.bytecodeVersion().message());
        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, report.suspiciousApiScan().status());
        assertFalse(report.valid(), "An incomplete security scan must not produce an overall valid result.");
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

    private Path createPluginJarWithCorruptedAdditionalClass() throws IOException {
        Path jar = temporaryDirectory.resolve("plugin-crc-mismatch-" + System.nanoTime() + ".jar");
        byte[] extraClass = classHeader(65);
        CRC32 crc = new CRC32();
        crc.update(extraClass);

        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("plugin.yml"));
            output.write("name: ExamplePlugin\\nversion: 1.0.0\\nmain: com.example.PluginMain\\n"
                    .getBytes(StandardCharsets.UTF_8));
            output.closeEntry();

            output.putNextEntry(new JarEntry("com/example/PluginMain.class"));
            output.write(classHeader(65));
            output.closeEntry();

            JarEntry corruptedEntry = new JarEntry("com/example/Additional.class");
            corruptedEntry.setMethod(JarEntry.STORED);
            corruptedEntry.setSize(extraClass.length);
            corruptedEntry.setCompressedSize(extraClass.length);
            corruptedEntry.setCrc(crc.getValue());
            output.putNextEntry(corruptedEntry);
            output.write(extraClass);
            output.closeEntry();
        }

        byte[] archive = Files.readAllBytes(jar);
        int centralDirectoryOffset = -1;
        for (int index = 0; index <= archive.length - 4; index++) {
            if ((archive[index] & 0xff) == 0x50
                    && (archive[index + 1] & 0xff) == 0x4b
                    && (archive[index + 2] & 0xff) == 0x01
                    && (archive[index + 3] & 0xff) == 0x02) {
                centralDirectoryOffset = index;
                break;
            }
        }
        if (centralDirectoryOffset < 0) {
            throw new IOException("ZIP central directory entry was not found.");
        }
        // The first central-directory entry is plugin.yml; locate the additional class entry.
        int additionalEntryOffset = -1;
        byte[] targetName = "com/example/Additional.class".getBytes(StandardCharsets.UTF_8);
        for (int index = centralDirectoryOffset; index <= archive.length - targetName.length; index++) {
            if ((archive[index] & 0xff) == 0x50
                    && (archive[index + 1] & 0xff) == 0x4b
                    && (archive[index + 2] & 0xff) == 0x01
                    && (archive[index + 3] & 0xff) == 0x02
                    && index + 46 + targetName.length <= archive.length) {
                boolean matches = true;
                for (int nameIndex = 0; nameIndex < targetName.length; nameIndex++) {
                    if (archive[index + 46 + nameIndex] != targetName[nameIndex]) {
                        matches = false;
                        break;
                    }
                }
                if (matches) {
                    additionalEntryOffset = index;
                    break;
                }
            }
        }
        if (additionalEntryOffset < 0) {
            throw new IOException("Additional class central-directory entry was not found.");
        }
        archive[additionalEntryOffset + 16] ^= 0x01;
        Files.write(jar, archive);
        return jar;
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
