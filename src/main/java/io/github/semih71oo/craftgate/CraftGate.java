package io.github.semih71oo.craftgate;

import io.github.semih71oo.craftgate.validation.PluginDescriptor;
import io.github.semih71oo.craftgate.validation.PluginValidationReport;
import io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult;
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
                System.out.println(Messages.text(language, "Language preference saved.", "Dil tercihi kaydedildi."));
                return 0;
            }
        }

        ArgParser.Result parsed = ArgParser.parse(args);
        if (parsed.help()) {
            ConsoleReporter.printHelp(language);
            return parsed.invalid() ? 2 : 0;
        }
        if (parsed.errorEnglish() != null) {
            error(language, parsed.errorEnglish(), parsed.errorTurkish());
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
            error(language, "Invalid file path: " + jarArgument,
                    "Dosya yolu geçersiz: " + jarArgument);
            return 2;
        }

        System.out.println(Messages.text(language, "CraftGate - Paper plugin checker", "CraftGate - Paper eklenti kontrol aracı"));
        System.out.println((Messages.text(language, "Inspecting file: ", "Kontrol edilen dosya: "))
                + jarPath.toAbsolutePath().normalize());
        if (targetJavaVersion != null) {
            System.out.println((Messages.text(language, "Target server Java version: ", "Hedef sunucu Java sürümü: ")) + targetJavaVersion);
        }
        System.out.println();

        PluginValidationReport report = PluginValidator.validate(jarPath, targetJavaVersion);

        if (jsonArgument != null) {
            Path jsonPath;
            try {
                jsonPath = Path.of(jsonArgument).toAbsolutePath().normalize();
            } catch (RuntimeException exception) {
                error(language, "Invalid JSON report path: " + jsonArgument,
                        "JSON rapor yolu geçersiz: " + jsonArgument);
                return 2;
            }
            if (jsonPath.equals(jarPath.toAbsolutePath().normalize())
                    || sameFileOrCannotVerify(jsonPath, jarPath)) {
                error(language, "The JSON report path must not overwrite the plugin JAR.",
                        "JSON rapor yolu eklenti JAR dosyasının üzerine yazamaz.");
                return 2;
            }
            try {
                Files.createDirectories(jsonPath.getParent());
                JsonReportWriter.write(jsonPath, jarPath, report);
                System.out.println((Messages.text(language, "JSON report saved: ", "JSON raporu kaydedildi: ")) + jsonPath);
            } catch (IOException | SecurityException exception) {
                error(language, "Could not write JSON report: " + exception.getMessage(),
                        "JSON raporu yazılamadı: " + exception.getMessage());
                return 2;
            }
        }
        ConsoleReporter.printCheck(language, Messages.text(language, "JAR archive", "JAR dosyası"),
                report.jar().readable(), localize(report.jar().message(), language));

        PluginYmlResult pluginYml = report.pluginYml();
        ConsoleReporter.printCheck(language, "plugin.yml", pluginYml.valid(),
                pluginYml.valid()
                        ? (Messages.text(language, "Required metadata is valid.", "Gerekli bilgiler doğru."))
                        : localize(String.join(" ", pluginYml.errors()), language));

        PluginDescriptor descriptor = pluginYml.descriptor();
        if (descriptor != null) {
            System.out.println("  " + (Messages.text(language, "Plugin name: ", "Eklenti adı: "))
                    + descriptor.name());
            System.out.println("  " + (Messages.text(language, "Version: ", "Sürüm: "))
                    + descriptor.version());
            System.out.println("  " + (Messages.text(language, "Main class: ", "Ana sınıf: "))
                    + descriptor.main());
            if (descriptor.apiVersion() != null) {
                System.out.println("  " + (Messages.text(language, "Paper API version: ", "Paper API sürümü: "))
                        + descriptor.apiVersion());
            } else {
                System.out.println("  " + (Messages.text(language, "[INFO] api-version is not specified; Paper may load this as a legacy plugin.", "[INFO] api-version belirtilmemiş; Paper eklentiyi eski (legacy) biçimde yükleyebilir.")));
            }
            if (!descriptor.depend().isEmpty()) {
                System.out.println("  " + (Messages.text(language, "Required dependencies: ", "Zorunlu bağımlılıklar: "))
                        + String.join(", ", descriptor.depend()));
            }
            if (!descriptor.softdepend().isEmpty()) {
                System.out.println("  " + (Messages.text(language, "Optional dependencies: ", "İsteğe bağlı bağımlılıklar: "))
                        + String.join(", ", descriptor.softdepend()));
            }
            if (!descriptor.loadbefore().isEmpty()) {
                System.out.println("  " + (Messages.text(language, "Load before: ", "Önce yüklenmesi gerekenler: "))
                        + String.join(", ", descriptor.loadbefore()));
            }
        }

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

        System.out.println();
        if (report.valid()) {
            if (report.suspiciousApiScan().status()
                    == SuspiciousApiScanResult.Status.SUSPICIOUS
                    || report.suspiciousApiScan().status()
                    == io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult.Status.INCONCLUSIVE) {
                System.out.println(Messages.text(language, "RESULT: BASE CHECKS PASS - Review the security scan findings separately.", "SONUÇ: TEMEL KONTROLLER BAŞARILI - Güvenlik taramasındaki bulguları ayrıca inceleyin."));
            } else {
                System.out.println(Messages.text(language, "RESULT: PASS - No issues were found by the current checks.", "SONUÇ: BAŞARILI - Mevcut kontrollerde sorun bulunmadı."));
            }
            return 0;
        }

        System.out.println(Messages.text(language, "RESULT: FAIL - Review the findings above.", "SONUÇ: BAŞARISIZ - Yukarıdaki bulguları inceleyin."));
        return 1;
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
            System.err.println("Could not save language preference. / Dil tercihi kaydedilemedi.");
        }
    }

    private static void error(Language language, String english, String turkish) {
        System.err.println(Messages.text(language, english, turkish));
    }

    private static String localize(String message, Language language) {
        return Messages.localize(message, language);
    }


}
