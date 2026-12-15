package io.github.semih71oo.craftgate.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exercises the complete validator with genuine compiled class files.
 * A tiny JavaPlugin API stub keeps this integration test independent of a live server.
 */
class CompiledPluginIntegrationTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void validatesCompiledPaperShapedPluginWithoutLoadingItsClasses() throws IOException {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler, "Tests must run on a full JDK, not a JRE.");

        Path sourceRoot = temporaryDirectory.resolve("src");
        Path classesRoot = temporaryDirectory.resolve("classes");
        Files.createDirectories(sourceRoot.resolve("org/bukkit/plugin/java"));
        Files.createDirectories(sourceRoot.resolve("com/example"));
        Files.createDirectories(classesRoot);

        Path apiSource = sourceRoot.resolve("org/bukkit/plugin/java/JavaPlugin.java");
        Files.writeString(apiSource, """
                package org.bukkit.plugin.java;
                public abstract class JavaPlugin {
                    public void onEnable() {}
                }
                """, StandardCharsets.UTF_8);

        Path pluginSource = sourceRoot.resolve("com/example/PluginMain.java");
        Files.writeString(pluginSource, """
                package com.example;
                public final class PluginMain extends org.bukkit.plugin.java.JavaPlugin {
                    @Override
                    public void onEnable() {
                        System.out.println("CraftGate integration fixture");
                    }
                }
                """, StandardCharsets.UTF_8);

        int compilerExitCode = compiler.run(
                null, null, null,
                "--release", "21",
                "-proc:none",
                "-d", classesRoot.toString(),
                apiSource.toString(),
                pluginSource.toString());
        assertEquals(0, compilerExitCode, "The Paper-shaped fixture must compile successfully.");

        Path jar = temporaryDirectory.resolve("compiled-paper-plugin.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("plugin.yml"));
            output.write(("name: CompiledFixture\\n"
                    + "version: 1.0.0\\n"
                    + "main: com.example.PluginMain\\n"
                    + "api-version: '1.21'\\n").getBytes(StandardCharsets.UTF_8));
            output.closeEntry();

            try (var classFiles = Files.walk(classesRoot)) {
                for (Path classFile : classFiles.filter(Files::isRegularFile).toList()) {
                    String entryName = classesRoot.relativize(classFile).toString()
                            .replace(classFile.getFileSystem().getSeparator(), "/");
                    output.putNextEntry(new JarEntry(entryName));
                    Files.copy(classFile, output);
                    output.closeEntry();
                }
            }
        }

        PluginValidationReport report = PluginValidator.validate(jar, 21);

        assertTrue(report.jar().readable());
        assertTrue(report.pluginYml().valid());
        assertTrue(report.mainClass().found());
        assertTrue(report.bytecodeVersion().readable());
        assertEquals("Java 21", report.bytecodeVersion().javaVersion());
        assertEquals(SuspiciousApiScanResult.Status.CLEAN, report.suspiciousApiScan().status());
        assertTrue(report.valid());
    }
}
