package io.github.semih71oo.craftgate.validation;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.zip.CRC32;

/**
 * Searches Java class-file constant pools for selected sensitive API references.
 *
 * This is a conservative triage check: references can be legitimate and their
 * presence does not prove that code invokes them or behaves maliciously.
 * No inspected class is loaded or executed.
 */
public final class SuspiciousApiScanner {

    private static final ScanLimits DEFAULT_LIMITS =
            new ScanLimits(10_000, 50_000, 1_000, 2 * 1024 * 1024, 64L * 1024 * 1024);

    record ScanLimits(
            int maxClasses,
            int maxEntries,
            int maxFindings,
            int maxClassBytes,
            long maxTotalClassBytes) {
        ScanLimits {
            if (maxClasses < 1 || maxEntries < 1 || maxFindings < 1
                    || maxClassBytes < 1 || maxTotalClassBytes < 1) {
                throw new IllegalArgumentException("Scan limits must be positive.");
            }
        }
    }

    private SuspiciousApiScanner() {
    }

    public static SuspiciousApiScanResult scan(java.nio.file.Path jarPath) {
        return scan(jarPath, DEFAULT_LIMITS);
    }

    static SuspiciousApiScanResult scan(java.nio.file.Path jarPath, ScanLimits limits) {
        if (jarPath == null) {
            return inconclusive(0, List.of(), "No JAR file path was provided; the security scan could not be started.");
        }
        JarValidationResult sizeResult = JarValidator.checkArchiveFileSize(jarPath, JarValidator.MAX_ARCHIVE_BYTES);
        if (sizeResult != null) {
            return inconclusive(0, List.of(), sizeResult.message());
        }
        try (JarFile jarFile = new JarFile(jarPath.toFile(), false)) {
            return scan(jarFile, limits);
        } catch (IOException | SecurityException exception) {
            return inconclusive(0, List.of(), "The archive could not be fully inspected.");
        }
    }

    static SuspiciousApiScanResult scan(JarFile jarFile) {
        return scan(jarFile, DEFAULT_LIMITS);
    }

    static SuspiciousApiScanResult scan(JarFile jarFile, ScanLimits limits) {
        return scan(ArchiveInspection.inspect(jarFile), jarFile, limits);
    }

    static SuspiciousApiScanResult scan(ArchiveInspection inspection, JarFile jarFile) {
        return scan(inspection, jarFile, DEFAULT_LIMITS);
    }

    static SuspiciousApiScanResult scan(
            ArchiveInspection inspection, JarFile jarFile, ScanLimits limits) {
        if (!inspection.result().readable()) {
            return inconclusive(0, List.of(), "The archive could not be fully inspected.");
        }
        List<SuspiciousApiScanResult.Finding> findings = new ArrayList<>();
        int scanned = 0;
        int scannedEntries = 0;
        long totalBytes = 0;

        try {
            for (JarEntry entry : inspection.entries()) {
                if (++scannedEntries > limits.maxEntries()) {
                    return inconclusive(scanned, findings,
                            "The archive-entry safety limit was reached; the scan is incomplete.");
                }
                if (entry.isDirectory()) {
                    continue;
                }
                inspectArchivePath(entry.getName(), findings);
                inspectResourceName(entry.getName(), findings);
                inspectFileType(entry.getName(), findings);
                if (findings.size() > limits.maxFindings()) {
                    return inconclusive(scanned, findings.subList(0, limits.maxFindings()),
                            "The finding-count safety limit was reached; the scan is incomplete.");
                }
                if (!entry.getName().endsWith(".class")) {
                    continue;
                }
                if (++scanned > limits.maxClasses()) {
                    return inconclusive(scanned - 1, findings,
                            "The class-count safety limit was reached; the scan is incomplete.");
                }

                byte[] classBytes;
                try (InputStream input = jarFile.getInputStream(entry)) {
                    classBytes = readLimited(input, limits.maxClassBytes());
                }
                if (classBytes == null) {
                    return inconclusive(scanned, findings,
                            "A class file exceeded the per-file size limit; the scan is incomplete.");
                }
                CRC32 checksum = new CRC32();
                checksum.update(classBytes);
                if (entry.getCrc() >= 0 && checksum.getValue() != entry.getCrc()) {
                    return inconclusive(scanned, findings,
                            "A class file failed ZIP CRC validation; the scan is incomplete.");
                }
                totalBytes += classBytes.length;
                if (totalBytes > limits.maxTotalClassBytes()) {
                    return inconclusive(scanned, findings,
                            "The total class-data safety limit was reached; the scan is incomplete.");
                }

                ParsedClass parsedClass;
                try {
                    parsedClass = readClassReferences(classBytes);
                } catch (IOException | RuntimeException exception) {
                    return inconclusive(scanned, findings,
                            "A class file could not be parsed safely: " + entry.getName());
                }
                inspect(entry.getName(), parsedClass, findings);
                if (findings.size() > limits.maxFindings()) {
                    return inconclusive(scanned, findings.subList(0, limits.maxFindings()),
                            "The finding-count safety limit was reached; the scan is incomplete.");
                }
            }
        } catch (IOException | SecurityException exception) {
            return inconclusive(scanned, findings, "The archive could not be fully inspected.");
        }

        boolean actionableFinding = findings.stream()
                .anyMatch(finding -> finding.severity().compareTo(
                        SuspiciousApiScanResult.Severity.MEDIUM) >= 0);
        return new SuspiciousApiScanResult(
                actionableFinding ? SuspiciousApiScanResult.Status.SUSPICIOUS
                        : SuspiciousApiScanResult.Status.CLEAN,
                scanned,
                findings,
                actionableFinding
                        ? "Medium- or high-severity indicators were found and need manual review."
                        : findings.isEmpty()
                        ? "No indicators from the current static checks were found. This is not proof of safety."
                        : "Only informational findings were found; no medium- or high-severity indicators were detected.");
    }

    private static void inspect(
            String classEntry,
            ParsedClass parsedClass,
            List<SuspiciousApiScanResult.Finding> findings) {
        Set<String> classNames = parsedClass.classNames();
        Set<MethodReference> methods = parsedClass.methodReferences();
        if (methods.contains(new MethodReference("java/lang/Runtime", "exec"))) {
            add(findings, SuspiciousApiScanResult.Severity.HIGH, "PROCESS_EXECUTION", "Process execution", classEntry,
                    "java/lang/Runtime + exec",
                    "The class references an API capable of starting an external process.");
        }
        if (classNames.contains("java/lang/ProcessBuilder")) {
            add(findings, SuspiciousApiScanResult.Severity.HIGH, "PROCESS_BUILDER", "Process execution", classEntry,
                    "java/lang/ProcessBuilder",
                    "The class references an API capable of starting an external process.");
        }
        if (methods.contains(new MethodReference("java/lang/ClassLoader", "defineClass"))
                || methods.contains(new MethodReference(
                        "java/lang/invoke/MethodHandles$Lookup", "defineClass"))
                || methods.contains(new MethodReference(
                        "java/lang/invoke/MethodHandles$Lookup", "defineHiddenClass"))
                || methods.contains(new MethodReference(
                        "java/lang/invoke/MethodHandles$Lookup", "defineHiddenClassWithClassData"))) {
            add(findings, SuspiciousApiScanResult.Severity.HIGH, "DYNAMIC_CLASS_LOADING", "Dynamic class loading", classEntry,
                    "ClassLoader / defineClass / MethodHandles.Lookup reference",
                    "The class references APIs that can define or load classes dynamically.");
        }
        if (classNames.contains("java/lang/ClassLoader")
                && !methods.contains(new MethodReference("java/lang/ClassLoader", "defineClass"))) {
            add(findings, SuspiciousApiScanResult.Severity.INFO, "CLASSLOADER_REFERENCE", "Class loading API", classEntry,
                    "java/lang/ClassLoader",
                    "A ClassLoader reference alone does not show that untrusted classes are loaded.");
        }
        if (classNames.contains("java/lang/reflect/Method")
                || classNames.contains("java/lang/reflect/Field")
                || classNames.contains("java/lang/reflect/Constructor")) {
            add(findings, SuspiciousApiScanResult.Severity.INFO, "REFLECTION", "Reflection", classEntry,
                    "java/lang/reflect API reference",
                    "The class references reflection APIs; this is common in legitimate frameworks too.");
        }
        if (classNames.contains("java/net/Socket")
                || classNames.contains("java/net/ServerSocket")
                || classNames.contains("java/net/DatagramSocket")
                || classNames.contains("java/net/MulticastSocket")
                || classNames.contains("java/net/HttpURLConnection")
                || classNames.contains("java/net/URLConnection")
                || classNames.contains("java/net/URL")
                || classNames.contains("java/net/http/HttpClient")
                || classNames.contains("java/net/http/HttpRequest")
                || classNames.contains("java/net/http/WebSocket")) {
            add(findings, SuspiciousApiScanResult.Severity.INFO, "NETWORK_ACCESS", "Network access", classEntry,
                    "java/net networking API reference",
                    "The class references networking APIs; online plugins may use these legitimately.");
        }
        if (methods.contains(new MethodReference("java/lang/System", "load"))
                || methods.contains(new MethodReference("java/lang/System", "loadLibrary"))
                || methods.contains(new MethodReference("java/lang/Runtime", "load"))
                || methods.contains(new MethodReference("java/lang/Runtime", "loadLibrary"))) {
            add(findings, SuspiciousApiScanResult.Severity.HIGH, "NATIVE_LIBRARY_LOADING", "Native library loading", classEntry,
                    "System.load / System.loadLibrary / Runtime.load / Runtime.loadLibrary",
                    "The class references native library loading, which requires additional trust review.");
        }
    }

    private static void inspectArchivePath(
            String entryName,
            List<SuspiciousApiScanResult.Finding> findings) {
        String portableName = entryName.replace('\\', '/');
        boolean absolutePath = portableName.startsWith("/")
                || portableName.matches("^[A-Za-z]:.*");
        boolean parentTraversal = java.util.Arrays.stream(portableName.split("/", -1))
                .anyMatch(segment -> segment.equals(".."));

        if (absolutePath || parentTraversal) {
            String evidence = absolutePath
                    ? "absolute archive path"
                    : "parent-directory traversal segment";
            add(findings, SuspiciousApiScanResult.Severity.MEDIUM,
                    "UNSAFE_ARCHIVE_PATH", "Unsafe archive entry path", entryName,
                    evidence,
                    "The archive entry uses an absolute or parent-traversal path. CraftGate does not extract files, "
                            + "but extracting this archive with another tool may write outside the intended directory. "
                            + "Review the entry and use a rebuilt archive with ordinary relative paths.");
        }
    }

    private static void inspectResourceName(
            String entryName,
            List<SuspiciousApiScanResult.Finding> findings) {
        String normalized = entryName.toLowerCase(java.util.Locale.ROOT);
        String tokenized = normalized.replaceAll("[^a-z0-9]+", " ").trim();
        String[] indicators = {
                "keylogger",
                "credential stealer",
                "password stealer",
                "credentialstealer",
                "passwordstealer",
                "infostealer",
                "backdoor",
                "malwaredropper",
                "maliciousdropper"
        };
        for (String indicator : indicators) {
            if ((" " + tokenized + " ").contains(" " + indicator + " ")) {
                add(findings, SuspiciousApiScanResult.Severity.MEDIUM, "SUSPICIOUS_RESOURCE_NAME", "Suspicious resource name", entryName,
                        indicator,
                        "The resource path contains a name commonly associated with unwanted software; verify its purpose.");
                return;
            }
        }
    }

    private static void inspectFileType(
            String entryName,
            List<SuspiciousApiScanResult.Finding> findings) {
        String normalized = entryName.toLowerCase(java.util.Locale.ROOT);
        int slash = normalized.lastIndexOf('/');
        int dot = normalized.lastIndexOf('.');
        if (dot <= slash || dot == normalized.length() - 1) {
            return;
        }

        String extension = normalized.substring(dot);
        String description = switch (extension) {
            case ".exe", ".dll", ".so", ".dylib" -> "native or platform executable";
            case ".bat", ".cmd", ".ps1", ".sh", ".vbs" -> "script or command file";
            case ".jar", ".zip" -> "nested archive";
            default -> null;
        };
        if (description != null) {
            add(findings, SuspiciousApiScanResult.Severity.MEDIUM, "SUSPICIOUS_FILE_TYPE", "Executable or nested payload",
                    entryName, extension,
                    "The archive contains a " + description
                            + ". This may be legitimate, but its presence should be reviewed.");
        }
    }

    private static void add(
            List<SuspiciousApiScanResult.Finding> findings,
            SuspiciousApiScanResult.Severity severity,
            String id,
            String category,
            String classEntry,
            String evidence,
            String explanation) {
        findings.add(new SuspiciousApiScanResult.Finding(
                id, category, classEntry, evidence, explanation, severity));
    }

    private static SuspiciousApiScanResult inconclusive(
            int scanned,
            List<SuspiciousApiScanResult.Finding> findings,
            String message) {
        return new SuspiciousApiScanResult(
                SuspiciousApiScanResult.Status.INCONCLUSIVE, scanned, findings, message);
    }

    private static byte[] readLimited(InputStream input, int limit) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > limit) {
                return null;
            }
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    private static void requireTag(int[] tags, int index, int expectedTag) throws IOException {
        if (index <= 0 || index >= tags.length || tags[index] != expectedTag) {
            throw new IOException("Invalid constant-pool reference.");
        }
    }

    private static String requireNonEmptyUtf8(String[] utf8, int index) throws IOException {
        if (index <= 0 || index >= utf8.length || utf8[index] == null || utf8[index].isEmpty()) {
            throw new IOException("Invalid empty constant-pool text reference.");
        }
        return utf8[index];
    }

    private record MethodReference(String owner, String name) { }
    private record ParsedClass(Set<String> classNames, Set<MethodReference> methodReferences) { }

    private static ParsedClass readClassReferences(byte[] bytes) throws IOException {
        Set<String> classNames = new HashSet<>();
        Set<MethodReference> methodReferences = new HashSet<>();

        try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (input.readInt() != 0xCAFEBABE) {
                throw new IOException("Invalid class-file magic.");
            }
            input.readUnsignedShort();
            int majorVersion = input.readUnsignedShort();
            int count = input.readUnsignedShort();
            if (count < 1 || count > bytes.length) {
                throw new IOException("Invalid constant pool size.");
            }
            String[] utf8 = new String[count];
            int[] classNameIndexes = new int[count];
            int[] referenceOwners = new int[count];
            int[] referenceNameAndTypes = new int[count];
            int[] nameAndTypeNames = new int[count];
            int[] nameAndTypeDescriptors = new int[count];
            int[] dynamicNameAndTypes = new int[count];
            int[] modulePackageNames = new int[count];
            int[] stringIndexes = new int[count];
            int[] methodTypeDescriptors = new int[count];
            int[] methodHandleKinds = new int[count];
            int[] methodHandleReferences = new int[count];
            int[] tags = new int[count];

            for (int index = 1; index < count; index++) {
                int tag = input.readUnsignedByte();
                tags[index] = tag;
                if ((tag == 17 && majorVersion < 55)
                        || (tag == 18 && majorVersion < 51)
                        || ((tag == 19 || tag == 20) && majorVersion < 53)) {
                    throw new IOException("Constant-pool tag is not valid for this class-file version.");
                }
                switch (tag) {
                    case 1 -> utf8[index] = input.readUTF();
                    case 3, 4 -> input.skipNBytes(4);
                    case 5, 6 -> {
                        if (index + 1 >= count) {
                            throw new IOException("Invalid two-slot constant-pool entry.");
                        }
                        input.skipNBytes(8);
                        index++;
                    }
                    case 7 -> classNameIndexes[index] = input.readUnsignedShort();
                    case 8 -> stringIndexes[index] = input.readUnsignedShort();
                    case 16 -> methodTypeDescriptors[index] = input.readUnsignedShort();
                    case 19, 20 -> modulePackageNames[index] = input.readUnsignedShort();
                    case 9, 10, 11 -> {
                        referenceOwners[index] = input.readUnsignedShort();
                        referenceNameAndTypes[index] = input.readUnsignedShort();
                    }
                    case 12 -> {
                        nameAndTypeNames[index] = input.readUnsignedShort();
                        nameAndTypeDescriptors[index] = input.readUnsignedShort();
                    }
                    case 17, 18 -> {
                        input.skipNBytes(2);
                        dynamicNameAndTypes[index] = input.readUnsignedShort();
                    }
                    case 15 -> {
                        methodHandleKinds[index] = input.readUnsignedByte();
                        methodHandleReferences[index] = input.readUnsignedShort();
                    }
                    default -> throw new IOException("Unknown constant-pool tag.");
                }
            }

            for (int index = 1; index < count; index++) {
                if (tags[index] == 7) {
                    int nameIndex = classNameIndexes[index];
                    requireTag(tags, nameIndex, 1);
                    classNames.add(requireNonEmptyUtf8(utf8, nameIndex));
                } else if (tags[index] == 12) {
                    requireTag(tags, nameAndTypeNames[index], 1);
                    requireTag(tags, nameAndTypeDescriptors[index], 1);
                    requireNonEmptyUtf8(utf8, nameAndTypeNames[index]);
                    requireNonEmptyUtf8(utf8, nameAndTypeDescriptors[index]);
                } else if (tags[index] == 17 || tags[index] == 18) {
                    requireTag(tags, dynamicNameAndTypes[index], 12);
                } else if (tags[index] == 8) {
                    requireTag(tags, stringIndexes[index], 1);
                } else if (tags[index] == 16) {
                    requireTag(tags, methodTypeDescriptors[index], 1);
                    requireNonEmptyUtf8(utf8, methodTypeDescriptors[index]);
                } else if (tags[index] == 15) {
                    int kind = methodHandleKinds[index];
                    int reference = methodHandleReferences[index];
                    if (kind < 1 || kind > 9 || reference <= 0 || reference >= tags.length) {
                        throw new IOException("Invalid method-handle constant-pool reference.");
                    }
                    int expectedTag = switch (kind) {
                        case 1, 2, 3, 4 -> 9;
                        case 5, 8 -> 10;
                        case 6, 7 -> -1;
                        case 9 -> 11;
                        default -> throw new IOException("Invalid method-handle reference kind.");
                    };
                    if (expectedTag == -1) {
                        if (tags[reference] != 10
                                && !(majorVersion >= 52 && tags[reference] == 11)) {
                            throw new IOException("Invalid method-handle method reference.");
                        }
                    } else {
                        requireTag(tags, reference, expectedTag);
                    }
                } else if (tags[index] == 19 || tags[index] == 20) {
                    int nameIndex = modulePackageNames[index];
                    requireTag(tags, nameIndex, 1);
                    requireNonEmptyUtf8(utf8, nameIndex);
                } else if (tags[index] == 9 || tags[index] == 10 || tags[index] == 11) {
                    int ownerIndex = referenceOwners[index];
                    int nameTypeIndex = referenceNameAndTypes[index];
                    requireTag(tags, ownerIndex, 7);
                    requireTag(tags, nameTypeIndex, 12);
                    if (tags[index] == 10 || tags[index] == 11) {
                        int ownerNameIndex = classNameIndexes[ownerIndex];
                        int methodNameIndex = nameAndTypeNames[nameTypeIndex];
                        methodReferences.add(new MethodReference(
                                requireNonEmptyUtf8(utf8, ownerNameIndex),
                                requireNonEmptyUtf8(utf8, methodNameIndex)));
                    }
                }
            }
        }
        return new ParsedClass(Set.copyOf(classNames), Set.copyOf(methodReferences));
    }
}
