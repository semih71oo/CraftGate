package io.github.semih71oo.craftgate.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.CRC32;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
    void rejectsArchiveAboveCompressedFileSizeLimit() throws IOException {
        Path jarPath = createJarWithEntries("one.txt");

        JarValidationResult result = JarValidator.checkArchiveFileSize(jarPath, 1);

        assertFalse(result == null);
        assertFalse(result.readable());
        assertTrue(result.message().contains("compressed file-size limit"));
    }

    @Test
    void acceptsArchiveAtExactCompressedFileSizeLimit() throws IOException {
        Path jarPath = createJarWithEntries("one.txt");

        JarValidationResult result =
                JarValidator.checkArchiveFileSize(jarPath, Files.size(jarPath));

        assertTrue(result == null);
    }

    @Test
    void rejectsArchiveOneByteAboveCompressedFileSizeLimit() throws IOException {
        Path jarPath = createJarWithEntries("one.txt");
        long limit = Files.size(jarPath) - 1;

        JarValidationResult result = JarValidator.checkArchiveFileSize(jarPath, limit);

        assertFalse(result == null);
        assertFalse(result.readable());
        assertTrue(result.message().contains("compressed file-size limit"));
    }

    @Test
    void rejectsArchiveWhenEntryCountLimitIsExceeded() throws IOException {
        Path jarPath = createJarWithEntries("one.txt", "two.txt");

        JarValidationResult result = JarValidator.validate(jarPath, 1);

        assertFalse(result.readable());
        assertTrue(result.message().contains("too many entries"));
    }

    @Test
    void acceptsArchiveWhenEntryCountExactlyMatchesLimit() throws IOException {
        Path jarPath = createJarWithEntries("one.txt", "two.txt");

        JarValidationResult result = JarValidator.validate(jarPath, 2);

        assertTrue(result.readable());
    }

    @Test
    void rejectsNonPositiveEntryCountLimit() {
        Path jarPath = temporaryDirectory.resolve("unused.jar");

        assertThrows(IllegalArgumentException.class, () -> JarValidator.validate(jarPath, 0));
    }

    @Test
    void rejectsArchiveWithDuplicateEntryNames() throws IOException {
        Path jarPath = temporaryDirectory.resolve("duplicate-entry.jar");
        Files.write(jarPath, createDuplicateEntryJar());

        JarValidationResult result = JarValidator.validate(jarPath);

        assertFalse(result.readable());
        assertTrue(result.message().contains("duplicate entry names"));
    }

    private Path createJarWithEntries(String... entryNames) throws IOException {
        Path jarPath = temporaryDirectory.resolve("entries-" + System.nanoTime() + ".jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jarPath))) {
            for (String entryName : entryNames) {
                output.putNextEntry(new JarEntry(entryName));
                output.write(entryName.getBytes(StandardCharsets.UTF_8));
                output.closeEntry();
            }
        }
        return jarPath;
    }

    private byte[] createDuplicateEntryJar() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] name = "duplicate.txt".getBytes(StandardCharsets.UTF_8);
        byte[][] data = {
                "first".getBytes(StandardCharsets.UTF_8),
                "second".getBytes(StandardCharsets.UTF_8)
        };
        int[] localOffsets = new int[data.length];
        long[] checksums = new long[data.length];

        try (DataOutputStream output = new DataOutputStream(bytes)) {
            for (int i = 0; i < data.length; i++) {
                CRC32 crc = new CRC32();
                crc.update(data[i]);
                checksums[i] = crc.getValue();
                localOffsets[i] = bytes.size();

                writeLittleEndianInt(output, 0x04034b50);
                writeLittleEndianShort(output, 20);
                writeLittleEndianShort(output, 0);
                writeLittleEndianShort(output, 0);
                writeLittleEndianShort(output, 0);
                writeLittleEndianShort(output, 0);
                writeLittleEndianInt(output, checksums[i]);
                writeLittleEndianInt(output, data[i].length);
                writeLittleEndianInt(output, data[i].length);
                writeLittleEndianShort(output, name.length);
                writeLittleEndianShort(output, 0);
                output.write(name);
                output.write(data[i]);
            }

            int centralDirectoryOffset = bytes.size();
            for (int i = 0; i < data.length; i++) {
                writeLittleEndianInt(output, 0x02014b50);
                writeLittleEndianShort(output, 20);
                writeLittleEndianShort(output, 20);
                writeLittleEndianShort(output, 0);
                writeLittleEndianShort(output, 0);
                writeLittleEndianShort(output, 0);
                writeLittleEndianShort(output, 0);
                writeLittleEndianInt(output, checksums[i]);
                writeLittleEndianInt(output, data[i].length);
                writeLittleEndianInt(output, data[i].length);
                writeLittleEndianShort(output, name.length);
                writeLittleEndianShort(output, 0);
                writeLittleEndianShort(output, 0);
                writeLittleEndianShort(output, 0);
                writeLittleEndianShort(output, 0);
                writeLittleEndianInt(output, 0);
                writeLittleEndianInt(output, localOffsets[i]);
                output.write(name);
            }
            int centralDirectorySize = bytes.size() - centralDirectoryOffset;

            writeLittleEndianInt(output, 0x06054b50);
            writeLittleEndianShort(output, 0);
            writeLittleEndianShort(output, 0);
            writeLittleEndianShort(output, data.length);
            writeLittleEndianShort(output, data.length);
            writeLittleEndianInt(output, centralDirectorySize);
            writeLittleEndianInt(output, centralDirectoryOffset);
            writeLittleEndianShort(output, 0);
        }
        return bytes.toByteArray();
    }

    private void writeLittleEndianShort(DataOutputStream output, int value) throws IOException {
        output.writeByte(value & 0xFF);
        output.writeByte((value >>> 8) & 0xFF);
    }

    private void writeLittleEndianInt(DataOutputStream output, long value) throws IOException {
        output.writeByte((int) (value & 0xFF));
        output.writeByte((int) ((value >>> 8) & 0xFF));
        output.writeByte((int) ((value >>> 16) & 0xFF));
        output.writeByte((int) ((value >>> 24) & 0xFF));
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
