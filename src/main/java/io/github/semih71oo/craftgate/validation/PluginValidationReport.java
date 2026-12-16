package io.github.semih71oo.craftgate.validation;

/**
 * Combined result of the current CraftGate plugin checks.
 *
 * @param jar archive readability result
 * @param pluginYml plugin.yml metadata result
 * @param mainClass declared main-class entry result
 * @param bytecodeVersion bytecode version result
 * @param suspiciousApiScan conservative static API-reference scan
 */
public record PluginValidationReport(
        JarValidationResult jar,
        PluginYmlResult pluginYml,
        MainClassResult mainClass,
        BytecodeVersionResult bytecodeVersion,
        SuspiciousApiScanResult suspiciousApiScan) {

    /**
     * Compatibility constructor for tests and callers that only provide the original checks.
     */
    public PluginValidationReport(
            JarValidationResult jar,
            PluginYmlResult pluginYml,
            MainClassResult mainClass,
            BytecodeVersionResult bytecodeVersion) {
        this(jar, pluginYml, mainClass, bytecodeVersion,
                SuspiciousApiScanResult.skipped("Static API scan was not requested."));
    }

    public boolean valid() {
        return jar.readable()
                && pluginYml.valid()
                && mainClass.found()
                && bytecodeVersion.readable()
                && !Boolean.FALSE.equals(bytecodeVersion.compatibleWithTarget())
                && suspiciousApiScan.status() != SuspiciousApiScanResult.Status.INCONCLUSIVE;
    }
}
