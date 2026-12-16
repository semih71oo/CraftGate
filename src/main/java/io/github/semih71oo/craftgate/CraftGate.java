package io.github.semih71oo.craftgate;

import io.github.semih71oo.craftgate.validation.PluginValidationReport;
import io.github.semih71oo.craftgate.validation.PluginValidator;
import io.github.semih71oo.craftgate.validation.PluginYmlResult;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Scanner;

/**
 * Command-line entry point for CraftGate.
 */
public final class CraftGate {

    private CraftGate() {
    }

    public static void main(String[] args) {
        int exitCode = run(args, new Scanner(System.in));
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    static int run(String[] args) {
        return run(args, new Scanner(System.in));
    }

    static int run(String[] args, Scanner input) {
        return run(args, input, defaultLanguageFile());
    }

    static int run(String[] args, Scanner input, Path languageFile) {
        boolean changeLanguage = args.length == 1 && "--language".equals(args[0]);
        Language language = loadLanguage(languageFile);
        if (changeLanguage || language == null) {
            language = ConsoleReporter.chooseLanguage(input);
            saveLanguage(languageFile, language);
            if (changeLanguage) {
                ConsoleReporter.printLanguageSaved(language);
                return 0;
            }
        }

        ArgParser.Result parsed = ArgParser.parse(args);
        if (parsed.help()) {
            ConsoleReporter.printHelp(language);
            return parsed.invalid() ? 2 : 0;
        }
        if (parsed.errorEnglish() != null) {
            ConsoleReporter.error(language, parsed.errorEnglish(), parsed.errorTurkish());
            return 2;
        }

        Integer targetJavaVersion = parsed.targetJavaVersion();
        String jarArgument = parsed.jarArgument();
        String jsonArgument = parsed.jsonArgument();
        boolean interactiveJava = parsed.interactiveJava();

        if (interactiveJava) {
            targetJavaVersion = ConsoleReporter.askForJavaVersion(input, language);
            if (targetJavaVersion == null) {
                return 2;
            }
        }
        if (jarArgument == null && (interactiveJava || targetJavaVersion != null)) {
            jarArgument = ConsoleReporter.askForJarPath(input, language);
        }
        if (jarArgument == null) {
            ConsoleReporter.printHelp(language);
            return 2;
        }

        Path jarPath;
        try {
            jarPath = Path.of(jarArgument);
        } catch (RuntimeException exception) {
            ConsoleReporter.error(language, "Invalid file path: " + jarArgument,
                    "Dosya yolu geçersiz: " + jarArgument);
            return 2;
        }

        ConsoleReporter.printStart(language, jarPath, targetJavaVersion);

        PluginValidationReport report = PluginValidator.validate(jarPath, targetJavaVersion);

        if (jsonArgument != null) {
            Path jsonPath;
            try {
                jsonPath = Path.of(jsonArgument).toAbsolutePath().normalize();
            } catch (RuntimeException exception) {
                ConsoleReporter.error(language, "Invalid JSON report path: " + jsonArgument,
                        "JSON rapor yolu geçersiz: " + jsonArgument);
                return 2;
            }
            if (jsonPath.equals(jarPath.toAbsolutePath().normalize())
                    || sameFileOrCannotVerify(jsonPath, jarPath)) {
                ConsoleReporter.error(language, "The JSON report path must not overwrite the plugin JAR.",
                        "JSON rapor yolu eklenti JAR dosyasının üzerine yazamaz.");
                return 2;
            }
            try {
                Files.createDirectories(jsonPath.getParent());
                JsonReportWriter.write(jsonPath, jarPath, report);
                ConsoleReporter.printJsonSaved(language, jsonPath);
            } catch (IOException | SecurityException exception) {
                ConsoleReporter.error(language, "Could not write JSON report: " + exception.getMessage(),
                        "JSON raporu yazılamadı: " + exception.getMessage());
                return 2;
            }
        }
        ConsoleReporter.printCheck(language, Messages.text(language, "JAR archive", "JAR dosyası"),
                report.jar().readable(), localize(report.jar().message(), language));

        PluginYmlResult pluginYml = report.pluginYml();
        String metadataFile = pluginYml.metadataFile() == null
                ? "plugin.yml / paper-plugin.yml" : pluginYml.metadataFile();
        ConsoleReporter.printCheck(language, metadataFile, pluginYml.valid(),
                pluginYml.valid()
                        ? (Messages.text(language, "Required metadata is valid.", "Gerekli bilgiler doğru."))
                        : localize(String.join(" ", pluginYml.errors()), language));

        ConsoleReporter.printPluginDescriptor(language, pluginYml.descriptor());
        ConsoleReporter.printPluginWarnings(language, pluginYml.warnings());

        ConsoleReporter.printCheck(language, Messages.text(language, "Main class", "Ana sınıf"),
                report.mainClass().found(), localize(report.mainClass().message(), language));
        ConsoleReporter.printCheck(language, Messages.text(language, "Java bytecode version", "Java bytecode sürümü"),
                report.bytecodeVersion().readable(), localize(report.bytecodeVersion().message(), language));
        if (report.bytecodeVersion().targetCompatibilityMessage() != null) {
            ConsoleReporter.printCheck(language, Messages.text(language, "Target Java compatibility", "Hedef Java uyumluluğu"),
                    Boolean.TRUE.equals(report.bytecodeVersion().compatibleWithTarget()),
                    localize(report.bytecodeVersion().targetCompatibilityMessage(), language));
        }

        ConsoleReporter.printSuspiciousApiScan(language, report);
        ConsoleReporter.printSeveritySummary(language, report);

        return ConsoleReporter.printFinalResult(language, report);
    }

    private static boolean sameFileOrCannotVerify(Path first, Path second) {
        // Reject every symbolic link, including dangling links whose targets do not exist yet.
        if (Files.isSymbolicLink(first)) {
            return true;
        }
        if (!Files.exists(first) || !Files.exists(second)) {
            return false;
        }
        try {
            return Files.isSameFile(first, second);
        } catch (IOException exception) {
            // Fail closed: do not risk overwriting a file whose identity cannot be verified.
            return true;
        }
    }

    private static Path defaultLanguageFile() {
        return Path.of(System.getProperty("user.home"), ".craftgate", "language");
    }

    private static Language loadLanguage(Path languageFile) {
        try {
            if (!Files.isRegularFile(languageFile)) {
                return null;
            }
            String saved = Files.readString(languageFile, StandardCharsets.UTF_8).trim();
            if ("ENGLISH".equals(saved)) return Language.ENGLISH;
            if ("TURKISH".equals(saved)) return Language.TURKISH;
        } catch (IOException | SecurityException ignored) {
            // Ask the user to choose again if the preference cannot be read.
        }
        return null;
    }

    private static void saveLanguage(Path languageFile, Language language) {
        try {
            Files.createDirectories(languageFile.getParent());
            Files.writeString(languageFile, language.name(), StandardCharsets.UTF_8);
        } catch (IOException | SecurityException exception) {
            ConsoleReporter.printLanguageSaveFailure();
        }
    }

    private static String localize(String message, Language language) {
        return Messages.localize(message, language);
    }


}
