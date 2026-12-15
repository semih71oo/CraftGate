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
    void detectsModernJavaHttpClientReferences() throws IOException {
        Path jar = createJar(classWithConstants(
                "java/net/http/HttpClient", "java/net/http/HttpRequest"));

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.SUSPICIOUS, result.status());
        assertTrue(result.findings().stream()
                .anyMatch(f -> f.ruleId().equals("NETWORK_ACCESS")));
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

    @Test
    void detectsSuspiciousResourceNamesWithoutExecutingOrOpeningThem() throws IOException {
        Path jar = createJarWithResource("assets/credential-stealer.dat");

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.SUSPICIOUS, result.status());
        assertTrue(result.findings().stream()
                .anyMatch(f -> f.ruleId().equals("SUSPICIOUS_RESOURCE_NAME")
                        && f.classEntry().equals("assets/credential-stealer.dat")));
    }

    @Test
    void doesNotFlagOrdinaryResourceNamesContainingUnrelatedWords() throws IOException {
        Path jar = createJarWithResource("assets/miner-textures.png");

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.CLEAN, result.status());
    }

    @Test
    void flagsExecutableAndNestedArchiveFileTypesCaseInsensitively() throws IOException {
        Path jar = createJarWithResources(
                "native/Helper.DLL",
                "scripts/maintenance.PS1",
                "bundled/dependency.jar");

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.SUSPICIOUS, result.status());
        assertEquals(3, result.findings().stream()
                .filter(f -> f.ruleId().equals("SUSPICIOUS_FILE_TYPE"))
                .count());
    }

    @Test
    void stopsWithInconclusiveStatusWhenFindingLimitIsExceeded() throws IOException {
        String[] resourceNames = new String[1_001];
        for (int i = 0; i < resourceNames.length; i++) {
            resourceNames[i] = "assets/backdoor-" + i + ".dat";
        }
        Path jar = createJarWithResources(resourceNames);

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
        assertEquals(1_000, result.findings().size());
        assertTrue(result.message().contains("finding-count safety limit"));
    }

    @Test
    void doesNotFlagOrdinaryPluginResourcesByFileType() throws IOException {
        Path jar = createJarWithResources(
                "assets/config.yml",
                "assets/messages.json",
                "assets/logo.png",
                "assets/readme.txt");

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.CLEAN, result.status());
        assertTrue(result.findings().isEmpty());
    }

    private Path createJarWithResources(String... resourceNames) throws IOException {
        Path jar = tempDir.resolve("resources-" + System.nanoTime() + ".jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            for (String resourceName : resourceNames) {
                output.putNextEntry(new JarEntry(resourceName));
                output.write(new byte[]{1, 2, 3});
                output.closeEntry();
            }
        }
        return jar;
    }

    private Path createJarWithResource(String resourceName) throws IOException {
        Path jar = tempDir.resolve("resource-" + System.nanoTime() + ".jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("assets/plugin-config.yml"));
            output.write("enabled: true".getBytes(StandardCharsets.UTF_8));
            output.closeEntry();
            output.putNextEntry(new JarEntry(resourceName));
            output.write(new byte[]{1, 2, 3});
            output.closeEntry();
        }
        return jar;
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
