package io.github.semih71oo.craftgate.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MainClassCheckerTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void findsDeclaredMainClassEntry() throws IOException {
        Path jar = createJar("com/example/PluginMain.class");
        PluginDescriptor descriptor = new PluginDescriptor("Example", "1.0", "com.example.PluginMain");

        MainClassResult result = MainClassChecker.check(jar, descriptor);

        assertTrue(result.found());
        assertEquals("com/example/PluginMain.class", result.classEntry());
    }

    @Test
    void reportsMissingMainClassEntry() throws IOException {
        Path jar = createJar("com/example/Other.class");
        PluginDescriptor descriptor = new PluginDescriptor("Example", "1.0", "com.example.PluginMain");

        MainClassResult result = MainClassChecker.check(jar, descriptor);

        assertFalse(result.found());
        assertTrue(result.message().contains("package and class name"));
        assertEquals("com/example/PluginMain.class", result.classEntry());
    }

    @Test
    void rejectsInvalidMainClassName() throws IOException {
        Path jar = createJar("readme.txt");
        PluginDescriptor descriptor = new PluginDescriptor("Example", "1.0", "not a class name");

        MainClassResult result = MainClassChecker.check(jar, descriptor);

        assertFalse(result.found());
        assertTrue(result.message().contains("fully qualified class name"));
        assertEquals(null, result.classEntry());
    }

    private Path createJar(String entryName) throws IOException {
        Path jar = temporaryDirectory.resolve("main-check-" + System.nanoTime() + ".jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry(entryName));
            output.write(new byte[]{0x01, 0x02, 0x03});
            output.closeEntry();
        }
        return jar;
    }
}
