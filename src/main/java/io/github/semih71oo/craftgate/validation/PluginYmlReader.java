package io.github.semih71oo.craftgate.validation;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.YAMLException;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Reads and validates the required metadata in a root-level plugin.yml.
 *
 * The inspected archive is never loaded as executable code.
 */
public final class PluginYmlReader {

    private static final String PLUGIN_YML = "plugin.yml";
    private static final int MAX_PLUGIN_YML_BYTES = 1_048_576;

    private PluginYmlReader() {
    }

    public static PluginYmlResult read(Path path) {
        if (path == null || !Files.isRegularFile(path)) {
            return failure(false, "The JAR file path is missing or is not a regular file.");
        }

        try (JarFile jarFile = new JarFile(path.toFile(), false)) {
            JarEntry pluginYml = null;
            Enumeration<JarEntry> entries = jarFile.entries();

            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (PLUGIN_YML.equals(entry.getName()) && !entry.isDirectory()) {
                    if (pluginYml != null) {
                        return failure(true, "The archive contains more than one root-level plugin.yml entry.");
                    }
                    pluginYml = entry;
                }
            }

            if (pluginYml == null) {
                return failure(false, "The JAR does not contain a root-level plugin.yml file.");
            }

            byte[] content;
            try (InputStream input = jarFile.getInputStream(pluginYml)) {
                content = readLimited(input);
            }

            return parse(content);
        } catch (IOException | SecurityException exception) {
            return failure(false, "The JAR or its plugin.yml file could not be read.");
        }
    }

    private static byte[] readLimited(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;

        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > MAX_PLUGIN_YML_BYTES) {
                throw new IOException("plugin.yml exceeds the size limit.");
            }
            output.write(buffer, 0, read);
        }

        return output.toByteArray();
    }

    private static PluginYmlResult parse(byte[] content) {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(20);
        options.setNestingDepthLimit(20);
        options.setCodePointLimit(MAX_PLUGIN_YML_BYTES);

        try {
            Yaml yaml = new Yaml(new SafeConstructor(options));
            Object loaded = yaml.load(new String(content, StandardCharsets.UTF_8));

            if (!(loaded instanceof Map<?, ?> values)) {
                return failure(true, "plugin.yml must contain a YAML mapping at its root.");
            }

            List<String> errors = new ArrayList<>();
            String name = requiredString(values, "name", errors);
            String version = requiredString(values, "version", errors);
            String main = requiredString(values, "main", errors);

            if (!errors.isEmpty()) {
                return new PluginYmlResult(true, null, errors);
            }

            return new PluginYmlResult(true, new PluginDescriptor(name, version, main), List.of());
        } catch (YAMLException exception) {
            return failure(true, "plugin.yml contains invalid or unsupported YAML.");
        }
    }

    private static String requiredString(Map<?, ?> values, String key, List<String> errors) {
        Object value = values.get(key);
        if (!(value instanceof String text) || text.isBlank()) {
            errors.add("Required field '" + key + "' is missing or is not a non-empty string.");
            return null;
        }
        return text.trim();
    }

    private static PluginYmlResult failure(boolean found, String message) {
        return new PluginYmlResult(found, null, List.of(message));
    }
}
