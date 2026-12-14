package io.github.semih71oo.craftgate;

import io.github.semih71oo.craftgate.validation.PluginDescriptor;
import io.github.semih71oo.craftgate.validation.PluginValidationReport;
import io.github.semih71oo.craftgate.validation.PluginValidator;
import io.github.semih71oo.craftgate.validation.PluginYmlResult;

import java.nio.file.Path;

/**
 * Command-line entry point for CraftGate.
 */
public final class CraftGate {

    private CraftGate() {
    }

    public static void main(String[] args) {
        int exitCode = run(args);
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    static int run(String[] args) {
        Integer targetJavaVersion = null;
        String jarArgument;

        if (args.length == 1 && !args[0].isBlank()) {
            jarArgument = args[0];
        } else if (args.length == 3 && "--target-java".equals(args[0])) {
            try {
                targetJavaVersion = Integer.parseInt(args[1]);
            } catch (NumberFormatException exception) {
                printUsage();
                return 2;
            }
            if (targetJavaVersion < 8 || targetJavaVersion > 99 || args[2].isBlank()) {
                printUsage();
                return 2;
            }
            jarArgument = args[2];
        } else {
            printUsage();
            return 2;
        }

        Path jarPath;
        try {
            jarPath = Path.of(jarArgument);
        } catch (RuntimeException exception) {
            System.err.println("Invalid file path: " + jarArgument);
            return 2;
        }

        System.out.println("CraftGate - Paper plugin release checker");
        System.out.println("Inspecting: " + jarPath.toAbsolutePath().normalize());
        if (targetJavaVersion != null) {
            System.out.println("Target server Java: " + targetJavaVersion);
        }
        System.out.println();

        PluginValidationReport report = PluginValidator.validate(jarPath, targetJavaVersion);

        printCheck("JAR archive", report.jar().readable(), report.jar().message());

        PluginYmlResult pluginYml = report.pluginYml();
        printCheck("plugin.yml", pluginYml.valid(),
                pluginYml.valid() ? "Required metadata is valid." : String.join(" ", pluginYml.errors()));

        PluginDescriptor descriptor = pluginYml.descriptor();
        if (descriptor != null) {
            System.out.println("  Name: " + descriptor.name());
            System.out.println("  Version: " + descriptor.version());
            System.out.println("  Main: " + descriptor.main());
        }

        printCheck("Main class", report.mainClass().found(), report.mainClass().message());
        printCheck("Bytecode version", report.bytecodeVersion().readable(),
                report.bytecodeVersion().message());
        if (report.bytecodeVersion().targetCompatibilityMessage() != null) {
            printCheck("Target Java compatibility",
                    Boolean.TRUE.equals(report.bytecodeVersion().compatibleWithTarget()),
                    report.bytecodeVersion().targetCompatibilityMessage());
        }

        System.out.println();
        if (report.valid()) {
            System.out.println("Result: PASS - no issues were found by the current checks.");
            return 0;
        }

        System.out.println("Result: FAIL - review the findings above.");
        return 1;
    }

    private static void printCheck(String name, boolean passed, String message) {
        System.out.println("[" + (passed ? "PASS" : "FAIL") + "] " + name + ": " + message);
    }

    private static void printUsage() {
        System.err.println("Usage: craftgate <plugin.jar>");
        System.err.println("   or: craftgate --target-java <8-99> <plugin.jar>");
        System.err.println("Checks a Paper plugin JAR without loading or executing its code.");
    }
}
