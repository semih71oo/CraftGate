package io.github.semih71oo.craftgate.validation;

/**
 * Result of reading class-file bytecode versions in a plugin archive.
 *
 * @param readable whether valid class-file headers were read
 * @param classFileMajorVersion highest class-file major version, or null when unavailable
 * @param javaVersion Java release corresponding to the highest class-file version, or null when unavailable
 * @param targetJavaVersion optional server Java release selected by the user
 * @param compatibleWithTarget whether the plugin bytecode fits the selected target, or null when not checked
 * @param message human-readable explanation of the bytecode scan
 * @param targetCompatibilityMessage human-readable target compatibility result, or null when not requested
 */
public record BytecodeVersionResult(
        boolean readable,
        Integer classFileMajorVersion,
        String javaVersion,
        Integer targetJavaVersion,
        Boolean compatibleWithTarget,
        String message,
        String targetCompatibilityMessage) {

    public static BytecodeVersionResult skipped(String reason) {
        return new BytecodeVersionResult(false, null, null, null, null, reason, null);
    }
}
