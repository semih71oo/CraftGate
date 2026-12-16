package io.github.semih71oo.craftgate.validation;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.YAMLException;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.NodeTuple;
import org.yaml.snakeyaml.nodes.ScalarNode;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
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

    private static final class PluginYmlTooLargeException extends IOException {
        private PluginYmlTooLargeException() {
            super("plugin.yml exceeds the supported size limit.");
        }
    }

    private PluginYmlReader() {
    }

    public static PluginYmlResult read(Path path) {
        if (path == null || !Files.isRegularFile(path)) {
            return failure(false, "The JAR file path is missing or is not a regular file. Select an existing plugin .jar file.");
        }
        try (JarFile jarFile = new JarFile(path.toFile(), false)) {
            return read(jarFile);
        } catch (IOException | SecurityException exception) {
            return failure(false, "The JAR or its plugin.yml file could not be read. Verify that the archive is complete and that you have permission to read it.");
        }
    }

    static PluginYmlResult read(JarFile jarFile) {
        return read(ArchiveInspection.inspect(jarFile), jarFile);
    }

    static PluginYmlResult read(ArchiveInspection inspection, JarFile jarFile) {
        if (!inspection.result().readable()) {
            return failure(false, "The JAR archive is not readable.");
        }
        long paperDescriptorCount = inspection.entries().stream()
                .filter(entry -> "paper-plugin.yml".equals(entry.getName()) && !entry.isDirectory())
                .count();
        if (paperDescriptorCount > 1) {
            return new PluginYmlResult(true, null,
                    List.of("The archive contains more than one root-level paper-plugin.yml entry. Keep exactly one paper-plugin.yml file at the JAR root."),
                    "paper-plugin.yml");
        }
        if (paperDescriptorCount == 1) {
            return PaperPluginYmlReader.read(inspection, jarFile);
        }
        try {
            JarEntry pluginYml = null;
            for (JarEntry entry : inspection.entries()) {
                if (PLUGIN_YML.equals(entry.getName()) && !entry.isDirectory()) {
                    if (pluginYml != null) {
                        return failure(true, "The archive contains more than one root-level plugin.yml entry. Keep exactly one plugin.yml file at the JAR root.");
                    }
                    pluginYml = entry;
                }
            }
    
            if (pluginYml == null) {
                return failure(false, "The JAR does not contain a root-level plugin.yml file. Add plugin.yml to the root of the plugin JAR, not inside a subfolder.");
            }
    
            byte[] content;
            try (InputStream input = jarFile.getInputStream(pluginYml)) {
                content = readLimited(input);
            }
    
            return parse(content);
            } catch (PluginYmlTooLargeException exception) {
            return failure(true,
                    "plugin.yml exceeds the 1 MiB size limit. Remove unnecessary content and rebuild the plugin JAR.");
        } catch (IOException | SecurityException exception) {
            return failure(false, "The JAR or its plugin.yml file could not be read. Verify that the archive is complete and readable.");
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
                throw new PluginYmlTooLargeException();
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
            String yamlText = new String(content, StandardCharsets.UTF_8);
            Node rootNode = yaml.compose(new StringReader(yamlText));
            Object loaded = yaml.load(yamlText);

            if (!(loaded instanceof Map<?, ?> values)) {
                return failure(true, "plugin.yml must contain a YAML mapping at its root. Start with key-value entries such as name: ExamplePlugin.");
            }

            List<String> errors = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            String name = requiredString(values, "name", errors);
            String version = requiredString(values, "version", errors);
            String main = requiredString(values, "main", errors);
            String apiVersion = optionalApiVersion(values, rootNode, errors, warnings);
            List<String> depend = optionalStringList(values, "depend", errors);
            List<String> softdepend = optionalStringList(values, "softdepend", errors);
            List<String> loadbefore = optionalStringList(values, "loadbefore", errors);

            if (name != null) {
                addSelfDependencyError(name, "depend", depend, errors);
                addSelfDependencyError(name, "softdepend", softdepend, errors);
                addSelfDependencyError(name, "loadbefore", loadbefore, errors);
            }
            addOverlapErrors(depend, softdepend, errors);

            if (!errors.isEmpty()) {
                return new PluginYmlResult(true, null, errors, PLUGIN_YML, warnings);
            }

            return new PluginYmlResult(true,
                    new PluginDescriptor(name, version, main, apiVersion, depend, softdepend, loadbefore),
                    List.of(), PLUGIN_YML, warnings);
        } catch (YAMLException exception) {
            return failure(true, "plugin.yml contains invalid or unsupported YAML. Check YAML indentation, colons, quotes, and list formatting.");
        }
    }


    private static String optionalApiVersion(Map<?, ?> values, Node rootNode,
                                              List<String> errors, List<String> warnings) {
        if (!values.containsKey("api-version")) return null;
        Node apiVersionNode = mappingValue(rootNode, "api-version");
        if (!(apiVersionNode instanceof ScalarNode scalar)) {
            errors.add("Field 'api-version' must be a quoted numeric version string such as '1.20.5'.");
            return null;
        }

        Object value = values.get("api-version");
        String version;
        if (scalar.getScalarStyle() == DumperOptions.ScalarStyle.PLAIN) {
            String raw = scalar.getValue().trim();
            if (!(value instanceof Number)) {
                errors.add("Field 'api-version' must be quoted unless it is a canonical unquoted numeric version such as 1.13.");
                return null;
            }
            if (!raw.matches("[0-9]{1,6}\\.[0-9]{1,6}")) {
                errors.add("Unquoted numeric 'api-version' must use major.minor format. Quote versions with three components.");
                return null;
            }
            try {
                String serverReads = Double.toString(Double.parseDouble(raw));
                if (!serverReads.equals(raw)) {
                    errors.add("Unquoted api-version '" + raw + "' is interpreted by YAML as '" + serverReads
                            + "'; quote it to preserve the intended version.");
                    return null;
                }
            } catch (NumberFormatException exception) {
                errors.add("Field 'api-version' must use a valid numeric version.");
                return null;
            }
            version = raw;
            warnings.add("Unquoted numeric api-version is accepted for compatibility, but should be quoted to preserve the intended version.");
        } else {
            if (!(value instanceof String text) || text.isBlank()) {
                errors.add("Optional field 'api-version' must be a quoted version string such as '1.20.5'.");
                return null;
            }
            version = text.trim();
        }

        if (!version.matches("[0-9]{1,6}\\.[0-9]{1,6}(\\.[0-9]{1,6})?")) {
            errors.add("Field 'api-version' must use major.minor or major.minor.patch numeric format.");
            return null;
        }
        String[] parts = version.split("\\.");
        int major = Integer.parseInt(parts[0]);
        int minor = Integer.parseInt(parts[1]);
        if (major < 1 || (major == 1 && minor < 13)) {
            errors.add("Field 'api-version' must be 1.13 or newer.");
            return null;
        }
        return version;
    }

    private static Node mappingValue(Node rootNode, String key) {
        if (!(rootNode instanceof MappingNode mapping)) return null;
        for (NodeTuple tuple : mapping.getValue()) {
            if (tuple.getKeyNode() instanceof ScalarNode keyNode && key.equals(keyNode.getValue())) {
                return tuple.getValueNode();
            }
        }
        return null;
    }

    private static List<String> optionalStringList(Map<?, ?> values, String key, List<String> errors) {
        if (!values.containsKey(key)) return List.of();
        Object value = values.get(key);
        if (!(value instanceof List<?> items)) {
            errors.add("Optional field '" + key + "' must be a YAML list of plugin names. Use a format such as depend: [CoreLib] or a multi-line YAML list.");
            return List.of();
        }
        List<String> names = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Object item : items) {
            if (!(item instanceof String text) || text.isBlank()) {
                errors.add("Every entry in '" + key + "' must be a non-empty string.");
                continue;
            }
            String name = text.trim();
            if (!seen.add(name.toLowerCase(Locale.ROOT))) {
                errors.add("Duplicate plugin name '" + name + "' in '" + key + "'.");
                continue;
            }
            names.add(name);
        }
        return List.copyOf(names);
    }

    private static void addSelfDependencyError(String pluginName, String field,
                                                List<String> dependencies, List<String> errors) {
        for (String dependency : dependencies) {
            if (pluginName.equalsIgnoreCase(dependency)) {
                errors.add("Plugin '" + pluginName + "' cannot list itself in '" + field + "'.");
            }
        }
    }

    private static void addOverlapErrors(List<String> depend, List<String> softdepend, List<String> errors) {
        Set<String> required = new HashSet<>();
        for (String name : depend) required.add(name.toLowerCase(Locale.ROOT));
        for (String name : softdepend) {
            if (required.contains(name.toLowerCase(Locale.ROOT))) {
                errors.add("Plugin '" + name + "' cannot be listed in both 'depend' and 'softdepend'.");
            }
        }
    }

    private static String requiredString(Map<?, ?> values, String key, List<String> errors) {
        Object value = values.get(key);
        if (!(value instanceof String text) || text.isBlank()) {
            String guidance = switch (key) {
                case "name" -> " Set name to a non-empty plugin name.";
                case "version" -> " Set version to a non-empty plugin version.";
                case "main" -> " Set main to the fully qualified Java class name, for example com.example.MyPlugin.";
                default -> " Provide a non-empty string value.";
            };
            errors.add("Required field '" + key + "' is missing or is not a non-empty string." + guidance);
            return null;
        }
        return text.trim();
    }

    private static PluginYmlResult failure(boolean found, String message) {
        return new PluginYmlResult(found, null, List.of(message));
    }
}
