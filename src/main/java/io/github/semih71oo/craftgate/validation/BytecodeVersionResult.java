package io.github.semih71oo.craftgate.validation;

/**
 * Result of reading the declared main class file's bytecode version.
 *
 * @param readable whether a valid class-file header was read
 * @param classFileMajorVersion class-file major version, or null when unavailable
 * @param javaVersion Java release corresponding to the class-file version, or null when unavailable
 * @param message human-readable explanation
 */
public record BytecodeVersionResult(
        boolean readable,
        Integer classFileMajorVersion,
        String javaVersion,
        String message) {

    public static BytecodeVersionResult skipped(String reason) {
        return new BytecodeVersionResult(false, null, null, reason);
    }
}
