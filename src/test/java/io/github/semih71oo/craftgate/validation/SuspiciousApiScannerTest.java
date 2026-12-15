package io.github.semih71oo.craftgate.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SuspiciousApiScannerTest {

    @TempDir
    Path tempDir;

    @Test
    void detectsSensitiveApiReferencesWithoutLoadingClass() throws IOException {
        Path jar = createJar(classWithConstants(
                "java/lang/Runtime", "exec", "java/net/URL"));

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.SUSPICIOUS, result.status());
        assertEquals(1, result.scannedClasses());
        assertTrue(result.findings().stream().anyMatch(f -> f.ruleId().equals("PROCESS_EXECUTION")));
        assertTrue(result.findings().stream().anyMatch(f -> f.ruleId().equals("NETWORK_ACCESS")));
    }

    @Test
    void reportsCleanWhenNoCurrentIndicatorsArePresent() throws IOException {
        Path jar = createJar(classWithConstants("com/example/Plugin", "onEnable"));

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.CLEAN, result.status());
        assertTrue(result.findings().isEmpty());
    }

    @Test
    void reportsInconclusiveForMalformedClassFile() throws IOException {
        Path jar = createJar(new byte[]{1, 2, 3, 4});

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
    }

    private Path createJar(byte[] classBytes) throws IOException {
        Path jar = tempDir.resolve("sample-" + System.nanoTime() + ".jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("com/example/Sample.class"));
            output.write(classBytes);
            output.closeEntry();
        }
        return jar;
    }

    private byte[] classWithConstants(String... constants) throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeInt(0xCAFEBABE);
            output.writeShort(0);
            output.writeShort(65);
            output.writeShort(constants.length + 1);
            for (String constant : constants) {
                output.writeByte(1);
                output.writeUTF(constant);
            }
        }
        return bytes.toByteArray();
    }
}
