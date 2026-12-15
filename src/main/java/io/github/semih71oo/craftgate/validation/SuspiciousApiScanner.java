package io.github.semih71oo.craftgate.validation;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Searches Java class-file constant pools for selected sensitive API references.
 *
 * This is a conservative triage check: references can be legitimate and their
 * presence does not prove that code invokes them or behaves maliciously.
 * No inspected class is loaded or executed.
 */
public final class SuspiciousApiScanner {

    private static final int MAX_CLASSES = 10_000;
    private static final int MAX_ENTRIES = 50_000;
    private static final int MAX_FINDINGS = 1_000;
    private static final int MAX_CLASS_BYTES = 2 * 1024 * 1024;
    private static final long MAX_TOTAL_CLASS_BYTES = 64L * 1024 * 1024;

    private SuspiciousApiScanner() {
    }

    public static SuspiciousApiScanResult scan(java.nio.file.Path jarPath) {
        List<SuspiciousApiScanResult.Finding> findings = new ArrayList<>();
        int scanned = 0;
        int scannedEntries = 0;
        long totalBytes = 0;

        try (JarFile jar = new JarFile(jarPath.toFile())) {
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (++scannedEntries > MAX_ENTRIES) {
                    return inconclusive(scanned, findings,
                            "The archive-entry safety limit was reached; the scan is incomplete.");
                }
                if (entry.isDirectory()) {
                    continue;
                }
                inspectResourceName(entry.getName(), findings);
                inspectFileType(entry.getName(), findings);
                if (findings.size() > MAX_FINDINGS) {
                    return inconclusive(scanned, findings.subList(0, MAX_FINDINGS),
                            "The finding-count safety limit was reached; the scan is incomplete.");
                }
                if (!entry.getName().endsWith(".class")) {
                    continue;
                }
                if (++scanned > MAX_CLASSES) {
                    return inconclusive(scanned - 1, findings,
                            "The class-count safety limit was reached; the scan is incomplete.");
                }

                byte[] classBytes;
                try (InputStream input = jar.getInputStream(entry)) {
                    classBytes = readLimited(input, MAX_CLASS_BYTES);
                }
                if (classBytes == null) {
                    return inconclusive(scanned, findings,
                            "A class file exceeded the per-file size limit; the scan is incomplete.");
                }
                totalBytes += classBytes.length;
                if (totalBytes > MAX_TOTAL_CLASS_BYTES) {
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
                if (findings.size() > MAX_FINDINGS) {
                    return inconclusive(scanned, findings.subList(0, MAX_FINDINGS),
                            "The finding-count safety limit was reached; the scan is incomplete.");
                }
            }
        } catch (IOException | SecurityException exception) {
            return inconclusive(scanned, findings, "The archive could not be fully inspected.");
        }

        if (!findings.isEmpty()) {
            return new SuspiciousApiScanResult(
                    SuspiciousApiScanResult.Status.SUSPICIOUS,
                    scanned,
                    findings,
                    "Potentially sensitive API or archive-content indicators were found and need manual review.");
        }
        return new SuspiciousApiScanResult(
                SuspiciousApiScanResult.Status.CLEAN,
                scanned,
                List.of(),
                "No indicators from the current static checks were found. This is not proof of safety.");
    }

    private static void inspect(
            String classEntry,
            ParsedClass parsedClass,
            List<SuspiciousApiScanResult.Finding> findings) {
        Set<String> classNames = parsedClass.classNames();
        Set<MethodReference> methods = parsedClass.methodReferences();
        if (methods.contains(new MethodReference("java/lang/Runtime", "exec"))) {
            add(findings, "PROCESS_EXECUTION", "Process execution", classEntry,
                    "java/lang/Runtime + exec",
                    "The class references an API capable of starting an external process.");
        }
        if (classNames.contains("java/lang/ProcessBuilder")) {
            add(findings, "PROCESS_BUILDER", "Process execution", classEntry,
                    "java/lang/ProcessBuilder",
                    "The class references an API capable of starting an external process.");
        }
        if (classNames.contains("java/lang/ClassLoader")
                || methods.stream().anyMatch(method -> method.name().equals("defineClass"))
                || classNames.contains("java/lang/invoke/MethodHandles$Lookup")) {
            add(findings, "DYNAMIC_CLASS_LOADING", "Dynamic class loading", classEntry,
                    "ClassLoader / defineClass / MethodHandles.Lookup reference",
                    "The class references APIs that can define or load classes dynamically.");
        }
        if (classNames.contains("java/lang/reflect/Method")
                || classNames.contains("java/lang/reflect/Field")
                || classNames.contains("java/lang/reflect/Constructor")) {
            add(findings, "REFLECTION", "Reflection", classEntry,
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
            add(findings, "NETWORK_ACCESS", "Network access", classEntry,
                    "java/net networking API reference",
                    "The class references networking APIs; online plugins may use these legitimately.");
        }
        if (classNames.contains("java/lang/System")
                && methods.contains(new MethodReference("java/lang/System", "loadLibrary"))) {
            add(findings, "NATIVE_LIBRARY_LOADING", "Native library loading", classEntry,
                    "java/lang/System + loadLibrary",
                    "The class references native library loading, which requires additional trust review.");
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
                "dropper"
        };
        for (String indicator : indicators) {
            if ((" " + tokenized + " ").contains(" " + indicator + " ")) {
                add(findings, "SUSPICIOUS_RESOURCE_NAME", "Suspicious resource name", entryName,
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
            add(findings, "SUSPICIOUS_FILE_TYPE", "Executable or nested payload",
                    entryName, extension,
                    "The archive contains a " + description
                            + ". This may be legitimate, but its presence should be reviewed.");
        }
    }

    private static void add(
            List<SuspiciousApiScanResult.Finding> findings,
            String id,
            String category,
            String classEntry,
            String evidence,
            String explanation) {
        findings.add(new SuspiciousApiScanResult.Finding(id, category, classEntry, evidence, explanation));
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

    private record MethodReference(String owner, String name) { }
    private record ParsedClass(Set<String> classNames, Set<MethodReference> methodReferences) { }

    private static ParsedClass readClassReferences(byte[] bytes) throws IOException {
        String[] utf8 = new String[bytes.length];
        int[] classNameIndexes = new int[bytes.length];
        int[] referenceOwners = new int[bytes.length];
        int[] referenceNameAndTypes = new int[bytes.length];
        int[] nameAndTypeNames = new int[bytes.length];
        Set<String> classNames = new HashSet<>();
        Set<MethodReference> methodReferences = new HashSet<>();

        try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (input.readInt() != 0xCAFEBABE) {
                throw new IOException("Invalid class-file magic.");
            }
            input.readUnsignedShort();
            input.readUnsignedShort();
            int count = input.readUnsignedShort();
            if (count < 1 || count > bytes.length) {
                throw new IOException("Invalid constant pool size.");
            }

            for (int index = 1; index < count; index++) {
                int tag = input.readUnsignedByte();
                switch (tag) {
                    case 1 -> utf8[index] = input.readUTF();
                    case 3, 4 -> input.skipNBytes(4);
                    case 5, 6 -> {
                        input.skipNBytes(8);
                        index++;
                    }
                    case 7 -> classNameIndexes[index] = input.readUnsignedShort();
                    case 8, 16, 19, 20 -> input.skipNBytes(2);
                    case 9, 10, 11 -> {
                        referenceOwners[index] = input.readUnsignedShort();
                        referenceNameAndTypes[index] = input.readUnsignedShort();
                    }
                    case 12 -> {
                        nameAndTypeNames[index] = input.readUnsignedShort();
                        input.readUnsignedShort();
                    }
                    case 17, 18 -> input.skipNBytes(4);
                    case 15 -> input.skipNBytes(3);
                    default -> throw new IOException("Unknown constant-pool tag.");
                }
            }

            for (int index = 1; index < count; index++) {
                int nameIndex = classNameIndexes[index];
                if (nameIndex > 0 && nameIndex < count && utf8[nameIndex] != null) {
                    classNames.add(utf8[nameIndex]);
                }

                int ownerIndex = referenceOwners[index];
                int nameTypeIndex = referenceNameAndTypes[index];
                if (ownerIndex > 0 && ownerIndex < count
                        && nameTypeIndex > 0 && nameTypeIndex < count) {
                    int ownerNameIndex = classNameIndexes[ownerIndex];
                    int methodNameIndex = nameAndTypeNames[nameTypeIndex];
                    if (ownerNameIndex > 0 && ownerNameIndex < count
                            && methodNameIndex > 0 && methodNameIndex < count
                            && utf8[ownerNameIndex] != null && utf8[methodNameIndex] != null) {
                        methodReferences.add(new MethodReference(
                                utf8[ownerNameIndex], utf8[methodNameIndex]));
                    }
                }
            }
        }
        return new ParsedClass(Set.copyOf(classNames), Set.copyOf(methodReferences));
    }
}
}
