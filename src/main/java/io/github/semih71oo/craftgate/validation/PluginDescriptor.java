package io.github.semih71oo.craftgate.validation;

import java.util.List;

/**
 * Metadata read from a Paper plugin.yml file.
 *
 * @param name plugin display name
 * @param version plugin version
 * @param main fully qualified main class name
 * @param apiVersion declared Paper API version, or null when omitted
 * @param depend required plugin dependencies
 * @param softdepend optional plugin dependencies
 * @param loadbefore plugins that should load after this plugin
 */
public record PluginDescriptor(
        String name, String version, String main, String apiVersion,
        List<String> depend, List<String> softdepend, List<String> loadbefore) {

    public PluginDescriptor {
        depend = List.copyOf(depend);
        softdepend = List.copyOf(softdepend);
        loadbefore = List.copyOf(loadbefore);
    }

    public PluginDescriptor(String name, String version, String main,
                            List<String> depend, List<String> softdepend, List<String> loadbefore) {
        this(name, version, main, null, depend, softdepend, loadbefore);
    }

    public PluginDescriptor(String name, String version, String main) {
        this(name, version, main, null, List.of(), List.of(), List.of());
    }
}
