package io.github.semih71oo.craftgate.validation;

import java.util.List;

/**
 * Result of locating and parsing a supported root-level plugin descriptor.
 *
 * @param found whether a supported descriptor entry was found
 * @param descriptor parsed required metadata, or null when parsing failed
 * @param errors validation errors in plain language
 * @param metadataFile selected descriptor file, or null when none was found
 */
public record PluginYmlResult(
        boolean found, PluginDescriptor descriptor, List<String> errors, String metadataFile) {

    public PluginYmlResult {
        errors = List.copyOf(errors);
    }

    public PluginYmlResult(boolean found, PluginDescriptor descriptor, List<String> errors) {
        this(found, descriptor, errors, descriptor == null ? null : descriptor.metadataFile());
    }

    public boolean valid() {
        return found && descriptor != null && errors.isEmpty();
    }
}
