package io.github.semih71oo.craftgate.validation;

/**
 * Combined result of the current CraftGate plugin checks.
 *
 * @param jar archive readability result
 * @param pluginYml plugin.yml metadata result
 * @param mainClass declared main-class entry result
 * @param bytecodeVersion bytecode version result
 */
public record PluginValidationReport(
        JarValidationResult jar,
        PluginYmlResult pluginYml,
        MainClassResult mainClass,
        BytecodeVersionResult bytecodeVersion) {

    public boolean valid() {
        return jar.readable()
                && pluginYml.valid()
                && mainClass.found()
                && bytecodeVersion.readable()
                && !Boolean.FALSE.equals(bytecodeVersion.compatibleWithTarget());
    }
}
