package io.github.semih71oo.craftgate.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Builds a small Paper-shaped plugin fixture with the JDK compiler and validates
 * the resulting JAR through the same public entry point used by the CLI.
 *
 * The Bukkit API stub is a compile-time fixture only and is deliberately not
 * packaged into the plugin JAR.
 */
class PaperPluginCompatibilityTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void validatesCompiledPaperPluginJarWithRealClassFilesAndMetadata() throws IOException {
        Path jar = createPaperPluginJar();
        String executionMarker = "craftgate.paper.fixture.loaded";
        System.clearProperty(executionMarker);

        PluginValidationReport report = PluginValidator.validate(jar, 21);

        assertNull(System.getProperty(executionMarker),
                "Validation must inspect plugin bytecode without initializing or executing plugin classes.");
        assertTrue(report.jar().readable(), report.jar().message());
        try (JarFile pluginJar = new JarFile(jar.toFile(), false)) {
            assertNull(pluginJar.getJarEntry("org/bukkit/plugin/java/JavaPlugin.class"),
                    "The compile-time Paper API stub must not be bundled into the plugin JAR.");
            assertNotNull(pluginJar.getJarEntry("com/example/MessageFormatter.class"),
                    "The plugin's helper class should be included in the built JAR.");
        }
        assertTrue(report.pluginYml().valid(), String.join("; ", report.pluginYml().errors()));
        assertEquals("ExamplePaperPlugin", report.pluginYml().descriptor().name());
        assertEquals("1.4.2", report.pluginYml().descriptor().version());
        assertEquals("1.20.6", report.pluginYml().descriptor().apiVersion());
        assertEquals(java.util.List.of("Vault"), report.pluginYml().descriptor().depend());
        assertEquals(java.util.List.of("PlaceholderAPI"), report.pluginYml().descriptor().softdepend());
        assertEquals(java.util.List.of("WorldGuard"), report.pluginYml().descriptor().loadbefore());

        assertTrue(report.mainClass().found(), report.mainClass().message());
        assertEquals("com/example/ExamplePlugin.class", report.mainClass().classEntry());
        assertTrue(report.bytecodeVersion().readable(), report.bytecodeVersion().message());
        assertEquals(65, report.bytecodeVersion().classFileMajorVersion());
        assertEquals(Boolean.TRUE, report.bytecodeVersion().compatibleWithTarget());
        assertEquals(SuspiciousApiScanResult.Status.CLEAN, report.suspiciousApiScan().status());
        assertTrue(report.suspiciousApiScan().findings().isEmpty());
        assertTrue(report.valid());
    }

    @Test
    void reportsCompiledPaperPluginAsIncompatibleWithOlderJavaTarget() throws IOException {
        Path jar = createPaperPluginJar();

        PluginValidationReport report = PluginValidator.validate(jar, 17);

        assertTrue(report.jar().readable(), report.jar().message());
        assertTrue(report.pluginYml().valid(), String.join("; ", report.pluginYml().errors()));
        assertTrue(report.mainClass().found(), report.mainClass().message());
        assertTrue(report.bytecodeVersion().readable(), report.bytecodeVersion().message());
        assertEquals(17, report.bytecodeVersion().targetJavaVersion());
        assertEquals(Boolean.FALSE, report.bytecodeVersion().compatibleWithTarget());
        assertTrue(report.bytecodeVersion().targetCompatibilityMessage().contains("requires Java 21"));
        assertTrue(report.suspiciousApiScan().findings().isEmpty());
        assertFalse(report.valid(), "A Java 21 plugin must not pass a Java 17 target check.");
    }

    private Path createPaperPluginJar() throws IOException {
        Path sourceRoot = Files.createDirectories(temporaryDirectory.resolve("sources"));
        Path apiSource = sourceRoot.resolve("org/bukkit/plugin/java/JavaPlugin.java");
        Path pluginSource = sourceRoot.resolve("com/example/ExamplePlugin.java");
        Path helperSource = sourceRoot.resolve("com/example/MessageFormatter.java");
        Files.createDirectories(apiSource.getParent());
        Files.createDirectories(pluginSource.getParent());

        Files.writeString(apiSource, """
                package org.bukkit.plugin.java;

                public class JavaPlugin {
                    public void onEnable() {
                    }
                }
                """, StandardCharsets.UTF_8);
        Files.writeString(pluginSource, """
                package com.example;

                import org.bukkit.plugin.java.JavaPlugin;

                public final class ExamplePlugin extends JavaPlugin {
                    static {
                        System.setProperty("craftgate.paper.fixture.loaded", "true");
                    }

                    @Override
                    public void onEnable() {
                        MessageFormatter.format("Paper compatibility fixture");
                    }
                }
                """, StandardCharsets.UTF_8);
        Files.writeString(helperSource, """
                package com.example;

                final class MessageFormatter {
                    private MessageFormatter() {
                    }

                    static String format(String value) {
                        return "[" + value + "]";
                    }
                }
                """, StandardCharsets.UTF_8);

        Path compiled = Files.createDirectories(temporaryDirectory.resolve("compiled"));
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler, "Tests require a full JDK with the Java compiler.");
        int exitCode = compiler.run(null, null, null,
                "--release", "21",
                "-d", compiled.toString(),
                apiSource.toString(),
                pluginSource.toString(),
                helperSource.toString());
        assertEquals(0, exitCode, "The Paper-shaped fixture must compile successfully.");

        Path jar = temporaryDirectory.resolve("example-paper-plugin.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            writeEntry(output, "plugin.yml", """
                    name: ExamplePaperPlugin
                    version: 1.4.2
                    main: com.example.ExamplePlugin
                    api-version: '1.20.6'
                    depend:
                      - Vault
                    softdepend:
                      - PlaceholderAPI
                    loadbefore:
                      - WorldGuard
                    """);
            Path pluginClasses = compiled.resolve("com/example");
            try (Stream<Path> files = Files.walk(pluginClasses)) {
                for (Path file : files.filter(Files::isRegularFile)
                        .filter(candidate -> candidate.toString().endsWith(".class"))
                        .sorted(Comparator.naturalOrder()).toList()) {
                    String entryName = compiled.relativize(file).toString().replace(java.io.File.separatorChar, '/');
                    output.putNextEntry(new JarEntry(entryName));
                    Files.copy(file, output);
                    output.closeEntry();
                }
            }
        }
        return jar;
    }

    private void writeEntry(JarOutputStream output, String name, String value) throws IOException {
        output.putNextEntry(new JarEntry(name));
        output.write(value.getBytes(StandardCharsets.UTF_8));
        output.closeEntry();
    }
}
