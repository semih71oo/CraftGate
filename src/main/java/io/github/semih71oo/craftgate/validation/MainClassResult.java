package io.github.semih71oo.craftgate.validation;

/**
 * Result of checking whether the declared plugin main class exists in the JAR.
 *
 * @param found whether the expected class entry exists
 * @param classEntry expected class entry path, or null when it cannot be derived
 * @param message plain-language result
 */
public record MainClassResult(boolean found, String classEntry, String message) {
}
