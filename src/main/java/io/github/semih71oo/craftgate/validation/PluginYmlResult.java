package io.github.semih71oo.craftgate.validation;

import java.util.List;

/**
 * Result of locating and parsing a supported root-level plugin descriptor.
 *
 * @param found whether a supported descriptor entry was found
 * @param descriptor parsed required metadata, or null when parsing failed
 * @param errors validation errors in plain language
 * @param metadataFile selected descriptor file, or null when none was found
 * @param warnings non-fatal metadata warnings
 */
public record PluginYmlResult(
        boolean found, PluginDescriptor descriptor, List<String> errors,
        String metadataFile, List<String> warnings) {

    public PluginYmlResult {
        errors = List.copyOf(errors);
        warnings = List.copyOf(warnings);
    }

    public PluginYmlResult(boolean found, PluginDescriptor descriptor, List<String> errors,
                           String metadataFile) {
        this(found, descriptor, errors, metadataFile, List.of());
    }

    public PluginYmlResult(boolean found, PluginDescriptor descriptor, List<String> errors) {
        this(found, descriptor, errors, descriptor == null ? null : descriptor.metadataFile(), List.of());
    }

    public boolean valid() {
        return found && descriptor != null && errors.isEmpty();
    }
}
