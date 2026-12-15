package io.github.semih71oo.craftgate.validation;

/**
 * One dependency declared by Paper's native paper-plugin.yml format.
 *
 * @param section bootstrap or server
 * @param name dependency plugin name
 * @param load requested load order (BEFORE, AFTER, or OMIT)
 * @param required whether the dependency is required
 * @param joinClasspath whether the dependency classpath is shared
 */
public record PaperPluginDependency(
        String section, String name, String load, boolean required, boolean joinClasspath) {
}
