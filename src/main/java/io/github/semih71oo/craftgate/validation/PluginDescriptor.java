package io.github.semih71oo.craftgate.validation;

import java.util.List;

/**
 * Metadata read from a supported Paper plugin descriptor.
 *
 * @param name plugin display name
 * @param version plugin version
 * @param main fully qualified main class name
 * @param apiVersion declared Paper API version, or null when omitted
 * @param depend required Bukkit-style dependencies
 * @param softdepend optional Bukkit-style dependencies
 * @param loadbefore plugins that should load after this plugin
 * @param metadataFile selected descriptor file
 * @param bootstrapper optional Paper bootstrapper class
 * @param loader optional Paper plugin loader class
 * @param paperDependencies structured Paper-native dependencies
 */
public record PluginDescriptor(
        String name, String version, String main, String apiVersion,
        List<String> depend, List<String> softdepend, List<String> loadbefore,
        String metadataFile, String bootstrapper, String loader,
        List<PaperPluginDependency> paperDependencies) {

    public PluginDescriptor {
        depend = List.copyOf(depend);
        softdepend = List.copyOf(softdepend);
        loadbefore = List.copyOf(loadbefore);
        metadataFile = metadataFile == null ? "plugin.yml" : metadataFile;
        paperDependencies = List.copyOf(paperDependencies);
    }

    public PluginDescriptor(String name, String version, String main, String apiVersion,
                            List<String> depend, List<String> softdepend, List<String> loadbefore) {
        this(name, version, main, apiVersion, depend, softdepend, loadbefore,
                "plugin.yml", null, null, List.of());
    }

    public PluginDescriptor(String name, String version, String main,
                            List<String> depend, List<String> softdepend, List<String> loadbefore) {
        this(name, version, main, null, depend, softdepend, loadbefore);
    }

    public PluginDescriptor(String name, String version, String main) {
        this(name, version, main, null, List.of(), List.of(), List.of());
    }
}
