package io.github.semih71oo.craftgate.validation;

import java.util.List;

/**
 * Result of locating and parsing plugin.yml in a plugin archive.
 *
 * @param found whether a root-level plugin.yml entry was found
 * @param descriptor parsed required metadata, or null when parsing failed
 * @param errors validation errors in plain language
 */
public record PluginYmlResult(boolean found, PluginDescriptor descriptor, List<String> errors) {

    public PluginYmlResult {
        errors = List.copyOf(errors);
    }

    public boolean valid() {
        return found && descriptor != null && errors.isEmpty();
    }
}
