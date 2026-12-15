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

                Set<String> constants;
                try {
                    constants = readUtf8Constants(classBytes);
                } catch (IOException | RuntimeException exception) {
                    return inconclusive(scanned, findings,
                            "A class file could not be parsed safely: " + entry.getName());
                }
                inspect(entry.getName(), constants, findings);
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
            Set<String> constants,
            List<SuspiciousApiScanResult.Finding> findings) {
        if (constants.contains("java/lang/Runtime") && constants.contains("exec")) {
            add(findings, "PROCESS_EXECUTION", "Process execution", classEntry,
                    "java/lang/Runtime + exec",
                    "The class references an API capable of starting an external process.");
        }
        if (constants.contains("java/lang/ProcessBuilder")) {
            add(findings, "PROCESS_BUILDER", "Process execution", classEntry,
                    "java/lang/ProcessBuilder",
                    "The class references an API capable of starting an external process.");
        }
        if (constants.contains("java/lang/ClassLoader")
                || constants.contains("defineClass")
                || constants.contains("java/lang/invoke/MethodHandles$Lookup")) {
            add(findings, "DYNAMIC_CLASS_LOADING", "Dynamic class loading", classEntry,
                    "ClassLoader / defineClass / MethodHandles.Lookup reference",
                    "The class references APIs that can define or load classes dynamically.");
        }
        if (constants.contains("java/lang/reflect/Method")
                || constants.contains("java/lang/reflect/Field")
                || constants.contains("java/lang/reflect/Constructor")) {
            add(findings, "REFLECTION", "Reflection", classEntry,
                    "java/lang/reflect API reference",
                    "The class references reflection APIs; this is common in legitimate frameworks too.");
        }
        if (constants.contains("java/net/Socket")
                || constants.contains("java/net/ServerSocket")
                || constants.contains("java/net/DatagramSocket")
                || constants.contains("java/net/MulticastSocket")
                || constants.contains("java/net/HttpURLConnection")
                || constants.contains("java/net/URLConnection")
                || constants.contains("java/net/URL")
                || constants.contains("java/net/http/HttpClient")
                || constants.contains("java/net/http/HttpRequest")
                || constants.contains("java/net/http/WebSocket")) {
            add(findings, "NETWORK_ACCESS", "Network access", classEntry,
                    "java/net networking API reference",
                    "The class references networking APIs; online plugins may use these legitimately.");
        }
        if (constants.contains("java/lang/System") && constants.contains("loadLibrary")) {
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

    private static Set<String> readUtf8Constants(byte[] bytes) throws IOException {
        Set<String> constants = new HashSet<>();
        try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (input.readInt() != 0xCAFEBABE) {
                throw new IOException("Invalid class-file magic.");
            }
            input.readUnsignedShort(); // minor version
            input.readUnsignedShort(); // major version
            int constantPoolCount = input.readUnsignedShort();
            if (constantPoolCount < 1) {
                throw new IOException("Invalid constant pool.");
            }

            for (int index = 1; index < constantPoolCount; index++) {
                int tag = input.readUnsignedByte();
                switch (tag) {
                    case 1 -> constants.add(input.readUTF());
                    case 3, 4 -> input.skipNBytes(4);
                    case 5, 6 -> {
                        input.skipNBytes(8);
                        index++;
                    }
                    case 7, 8, 16, 19, 20 -> input.skipNBytes(2);
                    case 9, 10, 11, 12, 17, 18 -> input.skipNBytes(4);
                    case 15 -> input.skipNBytes(3);
                    default -> throw new IOException("Unknown constant-pool tag.");
                }
            }
        }
        return constants;
    }
}
