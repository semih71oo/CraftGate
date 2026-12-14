package io.github.semih71oo.craftgate.validation;

/**
 * The result of checking whether a file can be read as a JAR archive.
 *
 * @param readable whether the archive could be opened and its entries listed
 * @param message a short explanation suitable for a user-facing report
 */
public record JarValidationResult(boolean readable, String message) {
}
