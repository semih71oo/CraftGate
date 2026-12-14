package io.github.semih71oo.craftgate.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PluginYmlReaderTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void readsRequiredMetadataFromPluginYml() throws IOException {
        Path jar = createJar("name: ExamplePlugin\nversion: 1.2.3\nmain: com.example.PluginMain\n");

        PluginYmlResult result = PluginYmlReader.read(jar);

        assertTrue(result.valid());
        assertEquals("ExamplePlugin", result.descriptor().name());
        assertEquals("1.2.3", result.descriptor().version());
        assertEquals("com.example.PluginMain", result.descriptor().main());
    }

    @Test
    void reportsMissingPluginYml() throws IOException {
        Path jar = temporaryDirectory.resolve("missing-plugin-yml.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("readme.txt"));
            output.write("No metadata here".getBytes(StandardCharsets.UTF_8));
            output.closeEntry();
        }

        PluginYmlResult result = PluginYmlReader.read(jar);

        assertFalse(result.found());
        assertFalse(result.valid());
        assertNull(result.descriptor());
    }

    @Test
    void rejectsMalformedYaml() throws IOException {
        Path jar = createJar("name: [unterminated\nversion: 1.0\nmain: example.Main\n");

        PluginYmlResult result = PluginYmlReader.read(jar);

        assertTrue(result.found());
        assertFalse(result.valid());
        assertNull(result.descriptor());
    }

    @Test
    void reportsMissingRequiredFields() throws IOException {
        Path jar = createJar("name: ExamplePlugin\n");

        PluginYmlResult result = PluginYmlReader.read(jar);

        assertFalse(result.valid());
        assertEquals(2, result.errors().size());
    }

    private Path createJar(String pluginYml) throws IOException {
        Path jar = temporaryDirectory.resolve("plugin-" + System.nanoTime() + ".jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("plugin.yml"));
            output.write(pluginYml.getBytes(StandardCharsets.UTF_8));
            output.closeEntry();
        }
        return jar;
    }
}
