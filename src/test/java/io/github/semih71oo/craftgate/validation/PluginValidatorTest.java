package io.github.semih71oo.craftgate.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PluginValidatorTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void acceptsPluginWithValidMetadataAndMainClassEntry() throws IOException {
        Path jar = createPluginJar(
                "name: ExamplePlugin\nversion: 1.0.0\nmain: com.example.PluginMain\n",
                "com/example/PluginMain.class");

        PluginValidationReport report = PluginValidator.validate(jar);

        assertTrue(report.jar().readable());
        assertTrue(report.pluginYml().valid());
        assertTrue(report.mainClass().found());
        assertTrue(report.valid());
    }

    @Test
    void rejectsPluginWhenDeclaredMainClassIsMissing() throws IOException {
        Path jar = createPluginJar(
                "name: ExamplePlugin\nversion: 1.0.0\nmain: com.example.PluginMain\n",
                "com/example/Other.class");

        PluginValidationReport report = PluginValidator.validate(jar);

        assertTrue(report.jar().readable());
        assertTrue(report.pluginYml().valid());
        assertFalse(report.mainClass().found());
        assertFalse(report.valid());
    }

    @Test
    void rejectsUnreadableArchive() throws IOException {
        Path jar = temporaryDirectory.resolve("not-a-jar.jar");
        Files.writeString(jar, "not a jar");

        PluginValidationReport report = PluginValidator.validate(jar);

        assertFalse(report.jar().readable());
        assertFalse(report.valid());
    }

    private Path createPluginJar(String pluginYml, String classEntry) throws IOException {
        Path jar = temporaryDirectory.resolve("plugin-" + System.nanoTime() + ".jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("plugin.yml"));
            output.write(pluginYml.getBytes(StandardCharsets.UTF_8));
            output.closeEntry();

            output.putNextEntry(new JarEntry(classEntry));
            output.write(new byte[]{0x01, 0x02, 0x03});
            output.closeEntry();
        }
        return jar;
    }
}
