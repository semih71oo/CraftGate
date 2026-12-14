package io.github.semih71oo.craftgate.validation;

/**
 * The required metadata read from a Paper plugin.yml file.
 *
 * @param name plugin display name
 * @param version plugin version
 * @param main fully qualified main class name
 */
public record PluginDescriptor(String name, String version, String main) {
}
