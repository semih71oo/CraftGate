package io.github.semih71oo.craftgate.validation;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Parses Paper's native paper-plugin.yml descriptor without loading plugin classes.
 */
final class PaperPluginYmlReader {
    private static final String FILE_NAME = "paper-plugin.yml";
    private static final int MAX_BYTES = 1_048_576;

    private PaperPluginYmlReader() {
    }

    static PluginYmlResult read(ArchiveInspection inspection, JarFile jarFile) {
        JarEntry descriptor = inspection.entries().stream()
                .filter(entry -> FILE_NAME.equals(entry.getName()) && !entry.isDirectory())
                .findFirst().orElse(null);
        if (descriptor == null) {
            return failure(false, "The JAR does not contain a root-level paper-plugin.yml file.");
        }

        try (InputStream input = jarFile.getInputStream(descriptor)) {
            byte[] content = readLimited(input);
            return parse(content);
        } catch (TooLargeException exception) {
            return failure(true, "paper-plugin.yml exceeds the 1 MiB size limit. Remove unnecessary content and rebuild the plugin JAR.");
        } catch (IOException | SecurityException exception) {
            return failure(true, "paper-plugin.yml could not be read. Verify that the archive is complete and readable.");
        }
    }

    private static byte[] readLimited(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int count;
        while ((count = input.read(buffer)) != -1) {
            total += count;
            if (total > MAX_BYTES) throw new TooLargeException();
            output.write(buffer, 0, count);
        }
        return output.toByteArray();
    }

    private static PluginYmlResult parse(byte[] content) {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(20);
        options.setNestingDepthLimit(20);
        options.setCodePointLimit(MAX_BYTES);
        try {
            Object loaded = new Yaml(new SafeConstructor(options))
                    .load(new String(content, StandardCharsets.UTF_8));
            if (!(loaded instanceof Map<?, ?> values)) {
                return failure(true, "paper-plugin.yml must contain a YAML mapping at its root.");
            }

            List<String> errors = new ArrayList<>();
            String name = requiredString(values, "name", errors);
            String version = requiredString(values, "version", errors);
            String main = requiredString(values, "main", errors);
            String apiVersion = apiVersion(values, errors);
            String bootstrapper = optionalClassName(values, "bootstrapper", errors);
            String loader = optionalClassName(values, "loader", errors);
            List<PaperPluginDependency> dependencies = dependencies(values, errors);

            if (!errors.isEmpty()) {
                return new PluginYmlResult(true, null, errors, FILE_NAME);
            }
            PluginDescriptor descriptor = new PluginDescriptor(
                    name, version, main, apiVersion, List.of(), List.of(), List.of(),
                    FILE_NAME, bootstrapper, loader, dependencies);
            return new PluginYmlResult(true, descriptor, List.of(), FILE_NAME);
        } catch (YAMLException exception) {
            return failure(true, "paper-plugin.yml contains invalid or unsupported YAML. Check indentation, quotes, duplicate keys, and list or mapping formatting.");
        }
    }

    private static String requiredString(Map<?, ?> values, String key, List<String> errors) {
        Object value = values.get(key);
        if (!(value instanceof String text) || text.isBlank()) {
            errors.add("Required field '" + key + "' in paper-plugin.yml is missing or is not a non-empty string.");
            return null;
        }
        return text.trim();
    }

    private static String apiVersion(Map<?, ?> values, List<String> errors) {
        if (!values.containsKey("api-version")) return null;
        Object value = values.get("api-version");
        if (!(value instanceof String text) || text.isBlank()) {
            errors.add("Optional field 'api-version' in paper-plugin.yml must be a quoted version string such as '26.3'.");
            return null;
        }
        String version = text.trim();
        if (!version.matches("[0-9]{1,6}\\.[0-9]{1,6}(\\.[0-9]{1,6})?")) {
            errors.add("Field 'api-version' in paper-plugin.yml must use major.minor or major.minor.patch numeric format.");
            return null;
        }
        String[] parts = version.split("\\.");
        int major = Integer.parseInt(parts[0]);
        int minor = Integer.parseInt(parts[1]);
        if (major < 1 || (major == 1 && minor < 13)) {
            errors.add("Field 'api-version' in paper-plugin.yml must be 1.13 or newer.");
            return null;
        }
        return version;
    }

    private static String optionalClassName(Map<?, ?> values, String key, List<String> errors) {
        if (!values.containsKey(key)) return null;
        Object value = values.get(key);
        if (!(value instanceof String text) || !qualifiedClassName(text.trim())) {
            errors.add("Optional field '" + key + "' in paper-plugin.yml must be a fully qualified Java class name.");
            return null;
        }
        return text.trim();
    }

    private static boolean qualifiedClassName(String value) {
        String[] parts = value.split("\\.", -1);
        if (parts.length < 2) return false;
        for (String part : parts) {
            if (part.isEmpty() || !Character.isJavaIdentifierStart(part.charAt(0))) return false;
            for (int i = 1; i < part.length(); i++) {
                if (!Character.isJavaIdentifierPart(part.charAt(i))) return false;
            }
        }
        return true;
    }

    private static List<PaperPluginDependency> dependencies(Map<?, ?> values, List<String> errors) {
        if (!values.containsKey("dependencies")) return List.of();
        Object raw = values.get("dependencies");
        if (!(raw instanceof Map<?, ?> sections)) {
            errors.add("Field 'dependencies' in paper-plugin.yml must be a mapping with 'bootstrap' and/or 'server' sections.");
            return List.of();
        }
        List<PaperPluginDependency> result = new ArrayList<>();
        for (Map.Entry<?, ?> sectionEntry : sections.entrySet()) {
            if (!(sectionEntry.getKey() instanceof String section)
                    || !List.of("bootstrap", "server").contains(section)) {
                errors.add("Paper dependency section names must be 'bootstrap' or 'server'.");
                continue;
            }
            if (!(sectionEntry.getValue() instanceof Map<?, ?> items)) {
                errors.add("Paper dependency section '" + section + "' must be a mapping of plugin names to options.");
                continue;
            }
            for (Map.Entry<?, ?> item : items.entrySet()) {
                if (!(item.getKey() instanceof String name) || name.isBlank()) {
                    errors.add("Every Paper dependency name must be a non-empty string.");
                    continue;
                }
                if (!(item.getValue() instanceof Map<?, ?> config)) {
                    errors.add("Paper dependency '" + name + "' must have a YAML mapping of options.");
                    continue;
                }
                String load = "OMIT";
                boolean loadValid = true;
                if (config.containsKey("load")) {
                    Object rawLoad = config.get("load");
                    if (!(rawLoad instanceof String text)
                            || !List.of("BEFORE", "AFTER", "OMIT").contains(text.trim().toUpperCase(Locale.ROOT))) {
                        errors.add("Paper dependency '" + name + "' field 'load' must be BEFORE, AFTER, or OMIT.");
                        loadValid = false;
                    } else {
                        load = text.trim().toUpperCase(Locale.ROOT);
                    }
                }
                Boolean required = booleanOption(config, "required", name, errors);
                Boolean joinClasspath = booleanOption(config, "join-classpath", name, errors);
                if (loadValid && required != null && joinClasspath != null) {
                    result.add(new PaperPluginDependency(section, name.trim(), load, required, joinClasspath));
                }
            }
        }
        return List.copyOf(result);
    }

    private static Boolean booleanOption(Map<?, ?> values, String key, String dependency, List<String> errors) {
        if (!values.containsKey(key)) return true;
        Object value = values.get(key);
        if (!(value instanceof Boolean bool)) {
            errors.add("Paper dependency '" + dependency + "' field '" + key + "' must be true or false.");
            return null;
        }
        return bool;
    }

    private static PluginYmlResult failure(boolean found, String message) {
        return new PluginYmlResult(found, null, List.of(message), FILE_NAME);
    }

    private static final class TooLargeException extends IOException {
    }
}
