package io.github.semih71oo.craftgate.validation;

/**
 * Combined result of the initial CraftGate plugin checks.
 *
 * @param jar archive readability result
 * @param pluginYml plugin.yml metadata result
 * @param mainClass declared main-class entry result
 */
public record PluginValidationReport(
        JarValidationResult jar,
        PluginYmlResult pluginYml,
        MainClassResult mainClass) {

    public boolean valid() {
        return jar.readable() && pluginYml.valid() && mainClass.found();
    }
}
