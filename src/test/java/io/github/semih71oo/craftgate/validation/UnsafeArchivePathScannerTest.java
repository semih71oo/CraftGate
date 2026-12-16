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

class UnsafeArchivePathScannerTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void flagsAbsoluteAndParentTraversalArchivePaths() throws IOException {
        Path jar = createJar(
                "../outside.txt",
                "assets/../../outside.dat",
                "/absolute/config.yml",
                "C:\\temp\\payload.bin");

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.SUSPICIOUS, result.status());
        assertEquals(4, result.findings().stream()
                .filter(finding -> finding.ruleId().equals("UNSAFE_ARCHIVE_PATH"))
                .count());
        assertTrue(result.findings().stream()
                .filter(finding -> finding.ruleId().equals("UNSAFE_ARCHIVE_PATH"))
                .allMatch(finding -> finding.severity() == SuspiciousApiScanResult.Severity.MEDIUM));
    }

    @Test
    void doesNotFlagOrdinaryRelativeArchivePaths() throws IOException {
        Path jar = createJar(
                "assets/config.yml",
                "com/example/Plugin.class",
                "META-INF/MANIFEST.MF");

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertFalse(result.findings().stream()
                .anyMatch(finding -> finding.ruleId().equals("UNSAFE_ARCHIVE_PATH")));
    }

    private Path createJar(String... entryNames) throws IOException {
        Path jar = temporaryDirectory.resolve("path-check-" + System.nanoTime() + ".jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            for (String entryName : entryNames) {
                output.putNextEntry(new JarEntry(entryName));
                output.write(new byte[]{1, 2, 3});
                output.closeEntry();
            }
        }
        return jar;
    }
}
