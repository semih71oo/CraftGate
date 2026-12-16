package io.github.semih71oo.craftgate.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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
        assertTrue(result.errors().get(0).contains("root of the plugin JAR"));
    }

    @Test
    void rejectsMalformedYaml() throws IOException {
        Path jar = createJar("name: [unterminated\nversion: 1.0\nmain: example.Main\n");
        PluginYmlResult result = PluginYmlReader.read(jar);
        assertTrue(result.found());
        assertFalse(result.valid());
        assertNull(result.descriptor());
        assertTrue(result.errors().get(0).contains("indentation"));
    }

    @Test
    void reportsMissingRequiredFields() throws IOException {
        Path jar = createJar("name: ExamplePlugin\n");
        PluginYmlResult result = PluginYmlReader.read(jar);
        assertFalse(result.valid());
        assertEquals(2, result.errors().size());
        assertTrue(result.errors().stream().anyMatch(error -> error.contains("Set version to a non-empty plugin version.")));
        assertTrue(result.errors().stream().anyMatch(error -> error.contains("Set main to the fully qualified Java class name")));
    }

    @Test
    void readsOptionalDependencyLists() throws IOException {
        Path jar = createJar("name: ExamplePlugin\nversion: \"1.0\"\nmain: example.Main\n"
                + "depend:\n  - CoreLib\nsoftdepend: [Metrics]\nloadbefore:\n  - OtherPlugin\n");
        PluginYmlResult result = PluginYmlReader.read(jar);
        assertTrue(result.valid());
        assertEquals(List.of("CoreLib"), result.descriptor().depend());
        assertEquals(List.of("Metrics"), result.descriptor().softdepend());
        assertEquals(List.of("OtherPlugin"), result.descriptor().loadbefore());
    }

    @Test
    void rejectsExplicitlyEmptyDependencyFields() throws IOException {
        Path jar = createJar("name: ExamplePlugin\nversion: '1.0'\nmain: example.Main\ndepend:\n");
        PluginYmlResult result = PluginYmlReader.read(jar);
        assertFalse(result.valid());
        assertTrue(result.errors().stream().anyMatch(error -> error.contains("must be a YAML list")));
    }

    @Test
    void rejectsDependencyFieldsThatAreNotLists() throws IOException {
        Path jar = createJar("name: ExamplePlugin\nversion: 1.0\nmain: example.Main\ndepend: CoreLib\n");
        PluginYmlResult result = PluginYmlReader.read(jar);
        assertFalse(result.valid());
        assertTrue(result.errors().stream().anyMatch(error -> error.contains("must be a YAML list")));
        assertTrue(result.errors().stream().anyMatch(error -> error.contains("depend: [CoreLib]")));
    }

    @Test
    void rejectsEmptyAndDuplicateDependencyNames() throws IOException {
        Path jar = createJar("name: ExamplePlugin\nversion: 1.0\nmain: example.Main\n"
                + "depend: [CoreLib, '', corelib]\n");
        PluginYmlResult result = PluginYmlReader.read(jar);
        assertFalse(result.valid());
        assertTrue(result.errors().stream().anyMatch(error -> error.contains("non-empty string")));
        assertTrue(result.errors().stream().anyMatch(error -> error.contains("Duplicate plugin name")));
    }

    @Test
    void rejectsSelfDependencyAndRequiredOptionalOverlap() throws IOException {
        Path jar = createJar("name: ExamplePlugin\nversion: 1.0\nmain: example.Main\n"
                + "depend: [CoreLib, ExamplePlugin]\nsoftdepend: [corelib]\n");
        PluginYmlResult result = PluginYmlReader.read(jar);
        assertFalse(result.valid());
        assertTrue(result.errors().stream().anyMatch(error -> error.contains("cannot list itself")));
        assertTrue(result.errors().stream().anyMatch(error -> error.contains("both 'depend' and 'softdepend'")));
    }

    @Test
    void readsValidApiVersionFormats() throws IOException {
        for (String version : List.of("1.13", "1.20.5", "26.3", "26.1.2")) {
            Path jar = createJar("name: ExamplePlugin\nversion: '1.0'\nmain: example.Main\n"
                    + "api-version: '" + version + "'\n");
            PluginYmlResult result = PluginYmlReader.read(jar);
            assertTrue(result.valid(), "Expected api-version " + version + " to be accepted");
            assertEquals(version, result.descriptor().apiVersion());
        }
    }

    @Test
    void acceptsOmittedApiVersionAsLegacyMetadata() throws IOException {
        Path jar = createJar("name: ExamplePlugin\nversion: '1.0'\nmain: example.Main\n");
        PluginYmlResult result = PluginYmlReader.read(jar);
        assertTrue(result.valid());
        assertNull(result.descriptor().apiVersion());
    }

    @Test
    void acceptsLuckPermsStyleUnquotedCanonicalNumericApiVersion() throws IOException {
        Path jar = createJar("name: LuckPerms\nversion: '5.5.95'\nmain: net.luckperms.platform.bukkit.LPBukkitPlugin\napi-version: 1.13\n");
        PluginYmlResult result = PluginYmlReader.read(jar);
        assertTrue(result.valid(), String.join("; ", result.errors()));
        assertEquals("1.13", result.descriptor().apiVersion());
        assertEquals(1, result.warnings().size());
        assertTrue(result.warnings().get(0).contains("should be quoted"));
    }

    @Test
    void rejectsLossyUnquotedApiVersions() throws IOException {
        for (String apiVersion : List.of("1.20", "1.10")) {
            Path jar = createJar("name: ExamplePlugin\nversion: '1.0'\nmain: example.Main\napi-version: " + apiVersion + "\n");
            PluginYmlResult result = PluginYmlReader.read(jar);
            assertFalse(result.valid(), "Expected lossy api-version " + apiVersion + " to be rejected");
            assertTrue(result.errors().stream().anyMatch(error -> error.contains("interpreted by YAML as")));
        }
    }

    @Test
    void acceptsCanonicalUnquotedLaterApiVersionWithWarning() throws IOException {
        Path jar = createJar("name: ExamplePlugin\nversion: '1.0'\nmain: example.Main\napi-version: 26.3\n");
        PluginYmlResult result = PluginYmlReader.read(jar);
        assertTrue(result.valid(), String.join("; ", result.errors()));
        assertEquals("26.3", result.descriptor().apiVersion());
        assertEquals(1, result.warnings().size());
    }

    @Test
    void keepsQuotedThreePartApiVersionAndRejectsUnquotedThreePartValue() throws IOException {
        Path quoted = createJar("name: ExamplePlugin\nversion: '1.0'\nmain: example.Main\napi-version: '1.20.5'\n");
        PluginYmlResult quotedResult = PluginYmlReader.read(quoted);
        assertTrue(quotedResult.valid(), String.join("; ", quotedResult.errors()));
        assertEquals("1.20.5", quotedResult.descriptor().apiVersion());

        Path unquoted = createJar("name: ExamplePlugin\nversion: '1.0'\nmain: example.Main\napi-version: 1.20.5\n");
        PluginYmlResult unquotedResult = PluginYmlReader.read(unquoted);
        assertFalse(unquotedResult.valid());
        assertTrue(unquotedResult.errors().stream().anyMatch(error -> error.contains("must be quoted")));
    }

    @Test
    void rejectsMalformedTooOldBooleanAndStructuredApiVersions() throws IOException {
        for (String apiVersion : List.of("'latest'", "'1.12'", "'1.20.5.1'", "true", "[1.20]", "{major: 1}")) {
            Path jar = createJar("name: ExamplePlugin\nversion: '1.0'\nmain: example.Main\napi-version: " + apiVersion + "\n");
            PluginYmlResult result = PluginYmlReader.read(jar);
            assertFalse(result.valid(), "Expected api-version " + apiVersion + " to be rejected");
            assertTrue(result.errors().stream().anyMatch(error -> error.contains("api-version")));
        }
    }

    @Test
    void rejectsDuplicateYamlKeys() throws IOException {
        Path jar = createJar("name: ExamplePlugin\nversion: '1.0'\nmain: example.Main\n"
                + "name: ShadowPlugin\n");

        PluginYmlResult result = PluginYmlReader.read(jar);

        assertFalse(result.valid());
        assertTrue(result.errors().get(0).contains("invalid or unsupported YAML"));
    }

    @Test
    void rejectsYamlWithTooManyAliases() throws IOException {
        StringBuilder yaml = new StringBuilder(
                "name: ExamplePlugin\nversion: '1.0'\nmain: example.Main\nbase: &shared [value]\n");
        for (int i = 0; i < 21; i++) {
            yaml.append("alias").append(i).append(": *shared\n");
        }
        Path jar = createJar(yaml.toString());

        PluginYmlResult result = PluginYmlReader.read(jar);

        assertFalse(result.valid());
        assertTrue(result.errors().get(0).contains("invalid or unsupported YAML"));
    }

    @Test
    void rejectsYamlExceedingNestingDepthLimit() throws IOException {
        String nested = "[".repeat(25) + "value" + "]".repeat(25);
        Path jar = createJar("name: ExamplePlugin\nversion: '1.0'\nmain: example.Main\nextra: "
                + nested + "\n");

        PluginYmlResult result = PluginYmlReader.read(jar);

        assertFalse(result.valid());
        assertTrue(result.errors().get(0).contains("invalid or unsupported YAML"));
    }

    @Test
    void reportsClearErrorWhenPluginYmlExceedsSizeLimit() throws IOException {
        String oversized = "name: ExamplePlugin\nversion: '1.0'\nmain: example.Main\n#"
                + "x".repeat(1_048_600);
        Path jar = createJar(oversized);

        PluginYmlResult result = PluginYmlReader.read(jar);

        assertTrue(result.found());
        assertFalse(result.valid());
        assertTrue(result.errors().get(0).contains("1 MiB size limit"));
    }

    @Test
    void readsPaperNativeDescriptorAndStructuredDependencies() throws IOException {
        Path jar = createPaperDescriptorJar("""
                name: NativePaperPlugin
                version: '2.0'
                main: example.paper.Main
                api-version: '26.3'
                bootstrapper: example.paper.Bootstrap
                loader: example.paper.Loader
                dependencies:
                  bootstrap:
                    RegistryPlugin:
                      load: BEFORE
                      required: true
                      join-classpath: false
                  server:
                    Metrics:
                      load: AFTER
                      required: false
                """);

        PluginYmlResult result = PluginYmlReader.read(jar);

        assertTrue(result.valid(), String.join("; ", result.errors()));
        assertEquals("paper-plugin.yml", result.metadataFile());
        assertEquals("NativePaperPlugin", result.descriptor().name());
        assertEquals("example.paper.Bootstrap", result.descriptor().bootstrapper());
        assertEquals("example.paper.Loader", result.descriptor().loader());
        assertEquals(2, result.descriptor().paperDependencies().size());
        assertEquals(new PaperPluginDependency("bootstrap", "RegistryPlugin",
                "BEFORE", true, false), result.descriptor().paperDependencies().get(0));
        assertEquals(new PaperPluginDependency("server", "Metrics",
                "AFTER", false, true), result.descriptor().paperDependencies().get(1));
        assertTrue(result.descriptor().depend().isEmpty());
    }

    @Test
    void selectsPaperNativeDescriptorWhenBothFormatsArePresent() throws IOException {
        Path jar = temporaryDirectory.resolve("both-descriptors-" + System.nanoTime() + ".jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("plugin.yml"));
            output.write("name: BukkitFormat\nversion: '1.0'\nmain: example.bukkit.Main\n"
                    .getBytes(StandardCharsets.UTF_8));
            output.closeEntry();
            output.putNextEntry(new JarEntry("paper-plugin.yml"));
            output.write("name: PaperFormat\nversion: '2.0'\nmain: example.paper.Main\n"
                    .getBytes(StandardCharsets.UTF_8));
            output.closeEntry();
        }

        PluginYmlResult result = PluginYmlReader.read(jar);

        assertTrue(result.valid(), String.join("; ", result.errors()));
        assertEquals("paper-plugin.yml", result.metadataFile());
        assertEquals("PaperFormat", result.descriptor().name());
    }

    @Test
    void rejectsMalformedPaperDependencyOptions() throws IOException {
        Path jar = createPaperDescriptorJar("""
                name: NativePaperPlugin
                version: '1.0'
                main: example.paper.Main
                dependencies:
                  server:
                    Metrics:
                      load: SIDEWAYS
                      required: yes-maybe
                """);

        PluginYmlResult result = PluginYmlReader.read(jar);

        assertFalse(result.valid());
        assertTrue(result.errors().stream().anyMatch(error -> error.contains("load")));
        assertTrue(result.errors().stream().anyMatch(error -> error.contains("required")));
    }

    private Path createPaperDescriptorJar(String yaml) throws IOException {
        Path jar = temporaryDirectory.resolve("paper-descriptor-" + System.nanoTime() + ".jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("paper-plugin.yml"));
            output.write(yaml.getBytes(StandardCharsets.UTF_8));
            output.closeEntry();
        }
        return jar;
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
