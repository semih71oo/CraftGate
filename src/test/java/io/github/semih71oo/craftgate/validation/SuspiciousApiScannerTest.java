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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SuspiciousApiScannerTest {

    @TempDir
    Path tempDir;

    @Test
    void reportsInconclusiveWhenJarPathIsNull() {
        SuspiciousApiScanResult result = SuspiciousApiScanner.scan((Path) null);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
        assertEquals(0, result.scannedClasses());
        assertTrue(result.message().contains("No JAR file path was provided"));
    }

    @Test
    void reportsInconclusiveForMalformedArchiveFile() throws IOException {
        Path jar = tempDir.resolve("malformed-archive.jar");
        Files.writeString(jar, "not a ZIP or JAR archive");

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
        assertEquals(0, result.scannedClasses());
        assertTrue(result.message().contains("could not be fully inspected"));
    }

    @Test
    void reportsInconclusiveWhenClassEntryHasCrcMismatch() throws IOException {
        Path jar = createJarWithCorruptedStoredClass();

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
        assertEquals(1, result.scannedClasses());
        assertTrue(result.message().contains("failed ZIP CRC validation"));
    }

    @Test
    void acceptsModernConstantPoolTagsOnSupportedClassVersions() throws IOException {
        Path jar = createJar(classWithModernConstantPool(65));

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.CLEAN, result.status());
    }

    @Test
    void rejectsModuleConstantPoolTagsOnOldClassVersions() throws IOException {
        Path jar = createJar(classWithModuleTag(52));

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
    }

    @Test
    void rejectsEmptyClassNameReferences() throws IOException {
        Path jar = createJar(classWithEmptyClassName());

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
    }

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

        assertEquals(SuspiciousApiScanResult.Status.CLEAN, result.status());
        assertTrue(result.findings().stream()
                .anyMatch(f -> f.ruleId().equals("NETWORK_ACCESS")
                        && f.severity() == SuspiciousApiScanResult.Severity.INFO));
    }

    @Test
    void detectsNativeLibraryLoadingMethodsAcrossSystemAndRuntime() throws IOException {
        Path systemJar = createJar(classWithMethodReference("java/lang/System", "load"));
        Path runtimeJar = createJar(classWithMethodReference("java/lang/Runtime", "loadLibrary"));

        SuspiciousApiScanResult systemResult = SuspiciousApiScanner.scan(systemJar);
        SuspiciousApiScanResult runtimeResult = SuspiciousApiScanner.scan(runtimeJar);

        assertTrue(systemResult.findings().stream()
                .anyMatch(f -> f.ruleId().equals("NATIVE_LIBRARY_LOADING")));
        assertTrue(runtimeResult.findings().stream()
                .anyMatch(f -> f.ruleId().equals("NATIVE_LIBRARY_LOADING")));
    }

    @Test
    void detectsMethodHandlesHiddenClassDefinition() throws IOException {
        Path jar = createJar(classWithMethodReference(
                "java/lang/invoke/MethodHandles$Lookup", "defineHiddenClass"));

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.SUSPICIOUS, result.status());
        assertTrue(result.findings().stream()
                .anyMatch(f -> f.ruleId().equals("DYNAMIC_CLASS_LOADING")));
    }

    @Test
    void doesNotFlagSensitiveApiNamesThatAppearOnlyAsPlainText() throws IOException {
        Path jar = createJar(classWithPlainText("java/lang/Runtime", "exec",
                "java/net/URL", "java/lang/ProcessBuilder"));

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.CLEAN, result.status());
        assertTrue(result.findings().isEmpty());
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
    void reportsInconclusiveForInvalidConstantPoolClassReference() throws IOException {
        Path jar = createJar(classWithInvalidClassReference());

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
        assertTrue(result.message().contains("could not be parsed safely"));
    }

    @Test
    void reportsInconclusiveForInvalidMethodHandleReference() throws IOException {
        Path jar = createJar(classWithInvalidMethodHandleReference());

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
    }

    @Test
    void reportsInconclusiveForInvalidMethodTypeDescriptorReference() throws IOException {
        Path jar = createJar(classWithInvalidMethodTypeReference());

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
    }

    @Test
    void reportsInconclusiveForInvalidMethodHandleKind() throws IOException {
        Path jar = createJar(classWithInvalidMethodHandleKind());

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
    }

    @Test
    void reportsInconclusiveForInvalidStringConstantReference() throws IOException {
        Path jar = createJar(classWithInvalidStringConstantReference());

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
    }

    @Test
    void acceptsValidMethodHandleConstantPoolReferences() throws IOException {
        Path jar = createJar(classWithValidMethodHandleReference());

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.SUSPICIOUS, result.status());
        assertTrue(result.findings().stream()
                .anyMatch(f -> f.ruleId().equals("PROCESS_EXECUTION")));
    }

    @Test
    void reportsInconclusiveForInvalidMethodReferenceOwner() throws IOException {
        Path jar = createJar(classWithInvalidMethodReference());

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
    }

    @Test
    void reportsInconclusiveForTruncatedTwoSlotConstant() throws IOException {
        Path jar = createJar(classWithTruncatedLongConstant());

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
    }

    @Test
    void doesNotTreatFieldReferencesAsMethodReferences() throws IOException {
        Path jar = createJar(classWithFieldReferenceOnly());

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.CLEAN, result.status());
        assertTrue(result.findings().isEmpty());
    }

    @Test
    void detectsSuspiciousResourceNamesWithoutExecutingOrOpeningThem() throws IOException {
        Path jar = createJarWithResource("assets/credential-stealer.dat");

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.SUSPICIOUS, result.status());
        assertTrue(result.findings().stream()
                .anyMatch(f -> f.ruleId().equals("SUSPICIOUS_RESOURCE_NAME")
                        && f.classEntry().equals("assets/credential-stealer.dat")
                        && f.severity() == SuspiciousApiScanResult.Severity.MEDIUM));
    }

    @Test
    void informationalApiReferencesDoNotMakeTheScanSuspicious() throws IOException {
        Path jar = createJar(classWithConstants(
                "java/lang/reflect/Method", "java/net/URL", "java/lang/ClassLoader"));

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.CLEAN, result.status());
        assertTrue(result.findings().size() >= 2);
        assertTrue(result.findings().stream()
                .allMatch(f -> f.severity() == SuspiciousApiScanResult.Severity.INFO));
    }

    @Test
    void dropperBlockAndListenerNamesAreNotSuspiciousResourceIndicators() throws IOException {
        Path jar = createJarWithResources(
                "assets/minecraft/textures/block/dropper_front.png",
                "com/example/DropperListener.class");

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertTrue(result.findings().stream()
                .noneMatch(f -> f.ruleId().equals("SUSPICIOUS_RESOURCE_NAME")));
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
                .filter(f -> f.ruleId().equals("SUSPICIOUS_FILE_TYPE")
                        && f.severity() == SuspiciousApiScanResult.Severity.MEDIUM)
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

    @Test
    void doesNotFlagBackupFilesOrNamesThatOnlyContainIndicatorWords() throws IOException {
        Path jar = createJarWithResources(
                "scripts/maintenance.ps1.txt",
                "bundled/dependency.jar.backup",
                "assets/backdoorish.png",
                "assets/dropper-block-texture.png");

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertTrue(result.findings().stream()
                .noneMatch(f -> f.ruleId().equals("SUSPICIOUS_FILE_TYPE")
                        || f.ruleId().equals("SUSPICIOUS_RESOURCE_NAME")));
    }

    @Test
    void suspiciousResourceNameProducesMediumSeverityAndSuspiciousStatus() throws IOException {
        Path jar = createJarWithResources("assets/backdoor.txt");

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.SUSPICIOUS, result.status());
        assertTrue(result.findings().stream().anyMatch(f ->
                f.ruleId().equals("SUSPICIOUS_RESOURCE_NAME")
                        && f.severity() == SuspiciousApiScanResult.Severity.MEDIUM));
    }

    @Test
    void executableFileTypeProducesMediumSeverityAndSuspiciousStatus() throws IOException {
        Path jar = createJarWithResources("payload/installer.exe");

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.SUSPICIOUS, result.status());
        assertTrue(result.findings().stream().anyMatch(f ->
                f.ruleId().equals("SUSPICIOUS_FILE_TYPE")
                        && f.severity() == SuspiciousApiScanResult.Severity.MEDIUM));
    }

    @Test
    void nestedJarFileTypeProducesMediumSeverityAndSuspiciousStatus() throws IOException {
        Path jar = createJarWithResources("lib/dependency.jar");

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.SUSPICIOUS, result.status());
        assertTrue(result.findings().stream().anyMatch(f ->
                f.ruleId().equals("SUSPICIOUS_FILE_TYPE")
                        && f.severity() == SuspiciousApiScanResult.Severity.MEDIUM));
    }

    @Test
    void reflectionAndUrlReferencesRemainInformationalAndClean() throws IOException {
        Path jar = createJar(classWithConstants(
                "java/lang/reflect/Method", "java/net/URL"));

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar);

        assertEquals(SuspiciousApiScanResult.Status.CLEAN, result.status());
        assertTrue(result.findings().stream().allMatch(f ->
                f.severity() == SuspiciousApiScanResult.Severity.INFO));
        assertTrue(result.message().contains("Only informational findings"));
    }

    @Test
    void stopsWhenArchiveEntryLimitIsExceeded() throws IOException {
        Path jar = createJarWithEntries("one.txt", "two.txt", "three.txt");
        SuspiciousApiScanner.ScanLimits limits =
                new SuspiciousApiScanner.ScanLimits(10, 2, 10, 1024, 1024);

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar, limits);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
        assertTrue(result.message().contains("archive-entry safety limit"));
    }

    @Test
    void stopsWhenClassCountLimitIsExceeded() throws IOException {
        Path jar = createJarWithEntries("one.class", "two.class");
        SuspiciousApiScanner.ScanLimits limits =
                new SuspiciousApiScanner.ScanLimits(1, 10, 10, 1024, 1024);

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar, limits);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
        assertTrue(result.message().contains("class-count safety limit"));
    }

    @Test
    void stopsWhenOneClassExceedsPerFileByteLimit() throws IOException {
        Path jar = createJarWithEntries("large.class");
        SuspiciousApiScanner.ScanLimits limits =
                new SuspiciousApiScanner.ScanLimits(10, 10, 10, 1, 1024);

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar, limits);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
        assertTrue(result.message().contains("per-file size limit"));
    }

    @Test
    void stopsWhenTotalClassDataLimitIsExceeded() throws IOException {
        Path jar = createJarWithEntries("first.class", "second.class");
        SuspiciousApiScanner.ScanLimits limits =
                new SuspiciousApiScanner.ScanLimits(10, 10, 10, 1024, 19);

        SuspiciousApiScanResult result = SuspiciousApiScanner.scan(jar, limits);

        assertEquals(SuspiciousApiScanResult.Status.INCONCLUSIVE, result.status());
        assertTrue(result.message().contains("total class-data safety limit"));
    }

    private Path createJarWithEntries(String... entryNames) throws IOException {
        Path jar = tempDir.resolve("limited-" + System.nanoTime() + ".jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            for (String entryName : entryNames) {
                output.putNextEntry(new JarEntry(entryName));
                output.write(entryName.endsWith(".class") ? classWithPlainText() : new byte[]{1, 2, 3});
                output.closeEntry();
            }
        }
        return jar;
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

    private Path createJarWithCorruptedStoredClass() throws IOException {
        Path jar = tempDir.resolve("crc-mismatch-" + System.nanoTime() + ".jar");
        String entryName = "com/example/Sample.class";
        byte[] classBytes = classWithPlainText("com/example/Sample");
        CRC32 crc = new CRC32();
        crc.update(classBytes);

        JarEntry entry = new JarEntry(entryName);
        entry.setMethod(JarEntry.STORED);
        entry.setSize(classBytes.length);
        entry.setCompressedSize(classBytes.length);
        entry.setCrc(crc.getValue());
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(entry);
            output.write(classBytes);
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
        archive[centralDirectoryOffset + 16] ^= 0x01;
        Files.write(jar, archive);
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

    private byte[] classWithModernConstantPool(int majorVersion) throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeInt(0xCAFEBABE);
            output.writeShort(0);
            output.writeShort(majorVersion);
            output.writeShort(9);
            output.writeByte(1);
            output.writeUTF("dynamicName");
            output.writeByte(1);
            output.writeUTF("Ljava/lang/Object;");
            output.writeByte(12);
            output.writeShort(1);
            output.writeShort(2);
            output.writeByte(17);
            output.writeShort(0);
            output.writeShort(3);
            output.writeByte(18);
            output.writeShort(0);
            output.writeShort(3);
            output.writeByte(1);
            output.writeUTF("sample.module");
            output.writeByte(19);
            output.writeShort(6);
            output.writeByte(20);
            output.writeShort(6);
        }
        return bytes.toByteArray();
    }

    private byte[] classWithModuleTag(int majorVersion) throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeInt(0xCAFEBABE);
            output.writeShort(0);
            output.writeShort(majorVersion);
            output.writeShort(3);
            output.writeByte(1);
            output.writeUTF("module-info");
            output.writeByte(19);
            output.writeShort(1);
        }
        return bytes.toByteArray();
    }

    private byte[] classWithEmptyClassName() throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeInt(0xCAFEBABE);
            output.writeShort(0);
            output.writeShort(65);
            output.writeShort(3);
            output.writeByte(1);
            output.writeUTF("");
            output.writeByte(7);
            output.writeShort(1);
        }
        return bytes.toByteArray();
    }

    private byte[] classWithMethodReference(String owner, String method) throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeInt(0xCAFEBABE);
            output.writeShort(0);
            output.writeShort(65);
            output.writeShort(7);
            output.writeByte(1);
            output.writeUTF(owner);
            output.writeByte(7);
            output.writeShort(1);
            output.writeByte(1);
            output.writeUTF(method);
            output.writeByte(1);
            output.writeUTF("()V");
            output.writeByte(12);
            output.writeShort(3);
            output.writeShort(4);
            output.writeByte(10);
            output.writeShort(2);
            output.writeShort(5);
        }
        return bytes.toByteArray();
    }

    private byte[] classWithInvalidClassReference() throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeInt(0xCAFEBABE);
            output.writeShort(0);
            output.writeShort(65);
            output.writeShort(2);
            output.writeByte(7);
            output.writeShort(9);
        }
        return bytes.toByteArray();
    }

    private byte[] classWithInvalidMethodReference() throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeInt(0xCAFEBABE);
            output.writeShort(0);
            output.writeShort(65);
            output.writeShort(2);
            output.writeByte(10);
            output.writeShort(9);
            output.writeShort(9);
        }
        return bytes.toByteArray();
    }

    private byte[] classWithInvalidMethodHandleReference() throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeInt(0xCAFEBABE);
            output.writeShort(0);
            output.writeShort(65);
            output.writeShort(2);
            output.writeByte(15);
            output.writeByte(5);
            output.writeShort(9);
        }
        return bytes.toByteArray();
    }

    private byte[] classWithInvalidMethodTypeReference() throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeInt(0xCAFEBABE);
            output.writeShort(0);
            output.writeShort(65);
            output.writeShort(2);
            output.writeByte(16);
            output.writeShort(9);
        }
        return bytes.toByteArray();
    }

    private byte[] classWithInvalidMethodHandleKind() throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeInt(0xCAFEBABE);
            output.writeShort(0);
            output.writeShort(65);
            output.writeShort(2);
            output.writeByte(15);
            output.writeByte(10);
            output.writeShort(1);
        }
        return bytes.toByteArray();
    }

    private byte[] classWithInvalidStringConstantReference() throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeInt(0xCAFEBABE);
            output.writeShort(0);
            output.writeShort(65);
            output.writeShort(2);
            output.writeByte(8);
            output.writeShort(9);
        }
        return bytes.toByteArray();
    }

    private byte[] classWithValidMethodHandleReference() throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeInt(0xCAFEBABE);
            output.writeShort(0);
            output.writeShort(65);
            output.writeShort(8);
            output.writeByte(1);
            output.writeUTF("java/lang/Runtime");
            output.writeByte(7);
            output.writeShort(1);
            output.writeByte(1);
            output.writeUTF("exec");
            output.writeByte(1);
            output.writeUTF("()V");
            output.writeByte(12);
            output.writeShort(3);
            output.writeShort(4);
            output.writeByte(10);
            output.writeShort(2);
            output.writeShort(5);
            output.writeByte(15);
            output.writeByte(5);
            output.writeShort(6);
        }
        return bytes.toByteArray();
    }

    private byte[] classWithTruncatedLongConstant() throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeInt(0xCAFEBABE);
            output.writeShort(0);
            output.writeShort(65);
            output.writeShort(2);
            output.writeByte(5);
            output.writeInt(123);
        }
        return bytes.toByteArray();
    }

    private byte[] classWithFieldReferenceOnly() throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeInt(0xCAFEBABE);
            output.writeShort(0);
            output.writeShort(65);
            output.writeShort(6);
            output.writeByte(1);
            output.writeUTF("java/lang/Runtime");
            output.writeByte(7);
            output.writeShort(1);
            output.writeByte(1);
            output.writeUTF("exec");
            output.writeByte(1);
            output.writeUTF("Ljava/lang/String;");
            output.writeByte(12);
            output.writeShort(3);
            output.writeShort(4);
            output.writeByte(9);
            output.writeShort(2);
            output.writeShort(5);
        }
        return bytes.toByteArray();
    }

    private byte[] classWithPlainText(String... values) throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeInt(0xCAFEBABE);
            output.writeShort(0);
            output.writeShort(65);
            output.writeShort(values.length + 1);
            for (String value : values) {
                output.writeByte(1);
                output.writeUTF(value);
            }
        }
        return bytes.toByteArray();
    }

    private byte[] classWithConstants(String... constants) throws IOException {
        java.util.List<String> utf8Values = new java.util.ArrayList<>(java.util.List.of(constants));
        boolean hasExec = java.util.Arrays.asList(constants).contains("exec");
        if (hasExec && !utf8Values.contains("java/lang/Runtime")) {
            utf8Values.add("java/lang/Runtime");
        }
        if (hasExec && !utf8Values.contains("exec")) {
            utf8Values.add("exec");
        }
        if (hasExec) {
            utf8Values.add("()V");
        }

        java.util.Map<String, Integer> utf8Indexes = new java.util.HashMap<>();
        int nextIndex = 1;
        for (String value : utf8Values) {
            utf8Indexes.putIfAbsent(value, nextIndex++);
        }
        java.util.List<String> classNames = utf8Values.stream()
                .filter(value -> value.contains("/"))
                .distinct()
                .toList();
        int classCount = classNames.size();
        int nameAndTypeIndex = hasExec ? nextIndex + classCount : 0;
        int methodRefIndex = hasExec ? nameAndTypeIndex + 1 : 0;
        int poolCount = nextIndex + classCount + (hasExec ? 2 : 0);

        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream output = new java.io.DataOutputStream(bytes)) {
            output.writeInt(0xCAFEBABE);
            output.writeShort(0);
            output.writeShort(65);
            output.writeShort(poolCount);
            for (String value : utf8Values) {
                output.writeByte(1);
                output.writeUTF(value);
            }
            java.util.Map<String, Integer> classIndexes = new java.util.HashMap<>();
            for (String className : classNames) {
                classIndexes.put(className, nextIndex++);
                output.writeByte(7);
                output.writeShort(utf8Indexes.get(className));
            }
            if (hasExec) {
                output.writeByte(12);
                output.writeShort(utf8Indexes.get("exec"));
                output.writeShort(utf8Indexes.get("()V"));
                output.writeByte(10);
                output.writeShort(classIndexes.get("java/lang/Runtime"));
                output.writeShort(nameAndTypeIndex);
            }
        }
        return bytes.toByteArray();
    }
}
