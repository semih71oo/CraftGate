package io.github.semih71oo.craftgate.validation;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/** Immutable snapshot of archive entries, enumerated exactly once. */
final class ArchiveInspection {
    private static final int MAX_ENTRIES = 50_000;
    private final List<JarEntry> entries;
    private final JarValidationResult result;

    private ArchiveInspection(List<JarEntry> entries, JarValidationResult result) {
        this.entries = List.copyOf(entries);
        this.result = result;
    }

    static ArchiveInspection inspect(JarFile jarFile) {
        return inspect(jarFile, MAX_ENTRIES);
    }

    static ArchiveInspection inspect(JarFile jarFile, int maxEntries) {
        if (maxEntries < 1) throw new IllegalArgumentException("The maximum entry count must be positive.");
        List<JarEntry> entries = new ArrayList<>();
        Set<String> names = new HashSet<>();
        try {
            var enumeration = jarFile.entries();
            while (enumeration.hasMoreElements()) {
                JarEntry entry = enumeration.nextElement();
                if (entries.size() >= maxEntries) {
                    return new ArchiveInspection(entries, new JarValidationResult(false,
                            "The archive contains too many entries to inspect safely. Rebuild the plugin JAR with fewer files."));
                }
                if (!names.add(entry.getName())) {
                    return new ArchiveInspection(entries, new JarValidationResult(false,
                            "The archive contains duplicate entry names. Rebuild the plugin JAR without duplicate files."));
                }
                entries.add(entry);
            }
            return new ArchiveInspection(entries, new JarValidationResult(true, "The JAR archive can be read."));
        } catch (IOException | SecurityException exception) {
            return new ArchiveInspection(entries, JarValidator.unreadableResult());
        }
    }

    List<JarEntry> entries() { return entries; }
    JarValidationResult result() { return result; }
}
