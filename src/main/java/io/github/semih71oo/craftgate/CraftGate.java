package io.github.semih71oo.craftgate;

import io.github.semih71oo.craftgate.validation.PluginDescriptor;
import io.github.semih71oo.craftgate.validation.PluginValidationReport;
import io.github.semih71oo.craftgate.validation.SeveritySummary;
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
            language = chooseLanguage(input);
            saveLanguage(languageFile, language);
            if (changeLanguage) {
                System.out.println(language == Language.TURKISH
                        ? "Dil tercihi kaydedildi." : "Language preference saved.");
                return 0;
            }
        }

        ArgParser.Result parsed = ArgParser.parse(args);
        if (parsed.help()) {
            printHelp(language);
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
            targetJavaVersion = askForJavaVersion(input, language);
            if (targetJavaVersion == null) {
                return 2;
            }
        }
        if (jarArgument == null && (interactiveJava || targetJavaVersion != null)) {
            jarArgument = askForJarPath(input, language);
        }
        if (jarArgument == null) {
            printHelp(language);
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

        System.out.println(language == Language.TURKISH
                ? "CraftGate - Paper eklenti kontrol aracı"
                : "CraftGate - Paper plugin checker");
        System.out.println((language == Language.TURKISH ? "Kontrol edilen dosya: " : "Inspecting file: ")
                + jarPath.toAbsolutePath().normalize());
        if (targetJavaVersion != null) {
            System.out.println((language == Language.TURKISH
                    ? "Hedef sunucu Java sürümü: " : "Target server Java version: ") + targetJavaVersion);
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
                System.out.println((language == Language.TURKISH
                        ? "JSON raporu kaydedildi: " : "JSON report saved: ") + jsonPath);
            } catch (IOException | SecurityException exception) {
                error(language, "Could not write JSON report: " + exception.getMessage(),
                        "JSON raporu yazılamadı: " + exception.getMessage());
                return 2;
            }
        }
        printCheck(language, language == Language.TURKISH ? "JAR dosyası" : "JAR archive",
                report.jar().readable(), localize(report.jar().message(), language));

        PluginYmlResult pluginYml = report.pluginYml();
        printCheck(language, "plugin.yml", pluginYml.valid(),
                pluginYml.valid()
                        ? (language == Language.TURKISH ? "Gerekli bilgiler doğru." : "Required metadata is valid.")
                        : localize(String.join(" ", pluginYml.errors()), language));

        PluginDescriptor descriptor = pluginYml.descriptor();
        if (descriptor != null) {
            System.out.println("  " + (language == Language.TURKISH ? "Eklenti adı: " : "Plugin name: ")
                    + descriptor.name());
            System.out.println("  " + (language == Language.TURKISH ? "Sürüm: " : "Version: ")
                    + descriptor.version());
            System.out.println("  " + (language == Language.TURKISH ? "Ana sınıf: " : "Main class: ")
                    + descriptor.main());
            if (descriptor.apiVersion() != null) {
                System.out.println("  " + (language == Language.TURKISH ? "Paper API sürümü: " : "Paper API version: ")
                        + descriptor.apiVersion());
            } else {
                System.out.println("  " + (language == Language.TURKISH
                        ? "[INFO] api-version belirtilmemiş; Paper eklentiyi eski (legacy) biçimde yükleyebilir."
                        : "[INFO] api-version is not specified; Paper may load this as a legacy plugin."));
            }
            if (!descriptor.depend().isEmpty()) {
                System.out.println("  " + (language == Language.TURKISH ? "Zorunlu bağımlılıklar: " : "Required dependencies: ")
                        + String.join(", ", descriptor.depend()));
            }
            if (!descriptor.softdepend().isEmpty()) {
                System.out.println("  " + (language == Language.TURKISH ? "İsteğe bağlı bağımlılıklar: " : "Optional dependencies: ")
                        + String.join(", ", descriptor.softdepend()));
            }
            if (!descriptor.loadbefore().isEmpty()) {
                System.out.println("  " + (language == Language.TURKISH ? "Önce yüklenmesi gerekenler: " : "Load before: ")
                        + String.join(", ", descriptor.loadbefore()));
            }
        }

        printCheck(language, language == Language.TURKISH ? "Ana sınıf" : "Main class",
                report.mainClass().found(), localize(report.mainClass().message(), language));
        printCheck(language, language == Language.TURKISH ? "Java bytecode sürümü" : "Java bytecode version",
                report.bytecodeVersion().readable(), localize(report.bytecodeVersion().message(), language));
        if (report.bytecodeVersion().targetCompatibilityMessage() != null) {
            printCheck(language, language == Language.TURKISH
                            ? "Hedef Java uyumluluğu" : "Target Java compatibility",
                    Boolean.TRUE.equals(report.bytecodeVersion().compatibleWithTarget()),
                    localize(report.bytecodeVersion().targetCompatibilityMessage(), language));
        }

        printSuspiciousApiScan(language, report);
        printSeveritySummary(language, report);

        System.out.println();
        if (report.valid()) {
            if (report.suspiciousApiScan().status()
                    == io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult.Status.SUSPICIOUS
                    || report.suspiciousApiScan().status()
                    == io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult.Status.INCONCLUSIVE) {
                System.out.println(language == Language.TURKISH
                        ? "SONUÇ: TEMEL KONTROLLER BAŞARILI - Güvenlik taramasındaki bulguları ayrıca inceleyin."
                        : "RESULT: BASE CHECKS PASS - Review the security scan findings separately.");
            } else {
                System.out.println(language == Language.TURKISH
                        ? "SONUÇ: BAŞARILI - Mevcut kontrollerde sorun bulunmadı."
                        : "RESULT: PASS - No issues were found by the current checks.");
            }
            return 0;
        }

        System.out.println(language == Language.TURKISH
                ? "SONUÇ: BAŞARISIZ - Yukarıdaki bulguları inceleyin."
                : "RESULT: FAIL - Review the findings above.");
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

    private static Language chooseLanguage(Scanner input) {
        System.out.println("==============================================");
        System.out.println("                  CRAFTGATE");
        System.out.println("==============================================");
        System.out.println("Select Language / Dil Seçin");
        System.out.println("1. English");
        System.out.println("2. Türkçe");
        System.out.print("> ");

        if (!input.hasNextLine()) {
            return Language.ENGLISH;
        }
        String choice = input.nextLine().trim();
        if ("1".equals(choice)) {
            return Language.ENGLISH;
        }
        if ("2".equals(choice)) {
            return Language.TURKISH;
        }
        System.out.println("Invalid choice. English will be used. / Geçersiz seçim. English kullanılacak.");
        return Language.ENGLISH;
    }

    private static Integer askForJavaVersion(Scanner input, Language language) {
        if (language == Language.TURKISH) {
            System.out.println("Sunucunuzun Java sürümünü öğrenelim.");
            System.out.println("1. Windows Başlat menüsüne CMD yazıp Komut İstemi'ni açın.");
            System.out.println("2. java -version yazıp Enter'a basın.");
            System.out.println("3. 21.0.2 görüyorsanız ana sürümünüz 21'dir.");
            System.out.print("Sunucunuzun Java ana sürümünü girin (ör. 21): ");
        } else {
            System.out.println("Let's find your server's Java version.");
            System.out.println("1. Open Command Prompt (CMD) from the Windows Start menu.");
            System.out.println("2. Type java -version and press Enter.");
            System.out.println("3. If you see 21.0.2, your major version is 21.");
            System.out.print("Enter your server's Java major version (e.g. 21): ");
        }

        if (!input.hasNextLine()) {
            error(language, "No input was received.", "Girdi alınamadı.");
            return null;
        }
        String value = input.nextLine().trim();
        try {
            int version = Integer.parseInt(value);
            if (version >= 8 && version <= 99) {
                return version;
            }
        } catch (NumberFormatException ignored) {
            // Show a localized validation message below.
        }
        error(language, "Invalid version. Enter a number from 8 to 99.",
                "Geçersiz sürüm. Lütfen 8-99 arasında bir sayı girin.");
        return null;
    }

    private static String askForJarPath(Scanner input, Language language) {
        System.out.println();
        if (language == Language.TURKISH) {
            System.out.println("Şimdi kontrol etmek istediğiniz .jar eklenti dosyasını seçin.");
            System.out.println("İpucu: Dosyayı CMD penceresine sürükleyip bırakabilirsiniz.");
            System.out.print("JAR dosyasının yolu: ");
        } else {
            System.out.println("Now provide the .jar plugin file you want to check.");
            System.out.println("Tip: You can drag and drop the file into the Command Prompt window.");
            System.out.print("JAR file path: ");
        }
        if (!input.hasNextLine()) {
            error(language, "The file path was not provided.", "Dosya yolu alınamadı.");
            return null;
        }
        String path = input.nextLine().trim();
        if (path.length() >= 2 && path.startsWith("\"") && path.endsWith("\"")) {
            path = path.substring(1, path.length() - 1);
        }
        if (path.isBlank()) {
            error(language, "The file path cannot be empty.", "Dosya yolu boş bırakılamaz.");
            return null;
        }
        return path;
    }


    private static void printSuspiciousApiScan(Language language, PluginValidationReport report) {
        var scan = report.suspiciousApiScan();
        if (scan.status() == io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult.Status.SKIPPED) {
            return;
        }
        String label = language == Language.TURKISH ? "Şüpheli API taraması" : "Suspicious API scan";
        String status = switch (scan.status()) {
            case CLEAN -> language == Language.TURKISH ? "CLEAN - yüksek önem seviyeli gösterge bulunmadı" : "CLEAN - no high-severity indicators found";
            case SUSPICIOUS -> language == Language.TURKISH ? "İNCELEME GEREKLİ - şüpheli API referansları bulundu" : "REVIEW REQUIRED - sensitive API references found";
            case INCONCLUSIVE -> language == Language.TURKISH ? "TAMAMLANAMADI - tarama kesin sonuca ulaşmadı" : "INCONCLUSIVE - scan could not finish";
            case SKIPPED -> "";
        };
        String severity = scan.status() == io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult.Status.CLEAN
                ? "INFO" : "WARNING";
        System.out.println("[" + severity + "] " + label + ": " + status);
        System.out.println("  " + scan.message());
        System.out.println("  " + (language == Language.TURKISH ? "İncelenen sınıf sayısı: " : "Classes inspected: ")
                + scan.scannedClasses());
        for (var finding : scan.findings()) {
            System.out.println("  - [" + finding.severity() + "] [" + finding.ruleId() + "] "
                    + finding.category() + " | " + finding.classEntry() + " | " + finding.evidence());
            System.out.println("    " + finding.explanation());
        }
        if (!scan.findings().isEmpty()) {
            System.out.println("  " + (language == Language.TURKISH
                    ? "Not: Bu göstergeler tek başına zararlı yazılım kanıtı değildir."
                    : "Note: These indicators alone are not proof of malware."));
        }
    }

    private static void printSeveritySummary(Language language, PluginValidationReport report) {
        SeveritySummary summary = SeveritySummary.from(report);
        int critical = summary.critical();
        int warning = summary.warning();
        int info = summary.info();

        if (language == Language.TURKISH) {
            System.out.println("Önem derecesi özeti: KRİTİK: " + critical
                    + " | UYARI: " + warning + " | BİLGİ: " + info);
        } else {
            System.out.println("Severity summary: CRITICAL: " + critical
                    + " | WARNING: " + warning + " | INFO: " + info);
        }
    }

    private static void printCheck(Language language, String name, boolean passed, String message) {
        String severity;
        if (passed) {
            severity = "INFO";
        } else if (name.toLowerCase().contains("bytecode")
                || name.toLowerCase().contains("java compatibility")
                || name.toLowerCase().contains("java uyumluluğu")) {
            severity = "WARNING";
        } else {
            severity = "CRITICAL";
        }
        System.out.println("[" + severity + "] " + name + ": " + message);
    }

    private static void error(Language language, String english, String turkish) {
        System.err.println(language == Language.TURKISH ? turkish : english);
    }

    private static String localize(String message, Language language) {
        return Messages.localize(message, language);
    }

    private static void printHelp(Language language) {
        System.out.println("==============================================");
        System.out.println("                  CRAFTGATE");
        System.out.println("==============================================");
        if (language == Language.TURKISH) {
            System.out.println("KOMUTLAR");
            System.out.println("  craftgate <eklenti.jar>");
            System.out.println("    Eklentiyi temel kontrollerden geçirir.");
            System.out.println();
            System.out.println("  craftgate --target-java <sürüm> <eklenti.jar>");
            System.out.println("    Eklentinin seçtiğiniz Java sürümüyle uyumunu kontrol eder.");
            System.out.println();
            System.out.println("  craftgate --target-java");
            System.out.println("    Java sürümünüzü ve JAR dosyasını adım adım sorar.");
            System.out.println();
            System.out.println("  craftgate --json <rapor.json> <eklenti.jar>");
            System.out.println("    Kontrol sonuçlarını JSON dosyasına kaydeder.");
            System.out.println();
            System.out.println("  craftgate --target-java 21 --json <rapor.json> <eklenti.jar>");
            System.out.println("    Java uyumluluğunu kontrol eder ve JSON raporu oluşturur.");
            System.out.println();
            System.out.println("  craftgate --language");
            System.out.println("    Kaydedilmiş dil tercihini değiştirir.");
            System.out.println();
            System.out.println("  craftgate --help");
            System.out.println("    Bu yardım ekranını gösterir.");
            System.out.println();
            System.out.println("JAVA SÜRÜMÜNÜ NASIL ÖĞRENİRSİNİZ?");
            System.out.println("  1. Windows Başlat menüsünde CMD aratıp açın.");
            System.out.println("  2. java -version komutunu yazıp Enter'a basın.");
            System.out.println("  3. 21.0.2 gibi bir çıktı görürseniz ana sürüm 21'dir.");
            System.out.println();
            System.out.println("ÖRNEK");
            System.out.println("  craftgate --target-java 21 plugins/ornek.jar");
            System.out.println();
            System.out.println("Not: CraftGate eklenti dosyasını çalıştırmaz; yalnızca içeriğini inceler.");
            System.out.println("Başarılı sonuç, eklentinin tamamen güvenli olduğunu garanti etmez.");
        } else {
            System.out.println("COMMANDS");
            System.out.println("  craftgate <plugin.jar>");
            System.out.println("    Runs the basic checks on a plugin.");
            System.out.println();
            System.out.println("  craftgate --target-java <version> <plugin.jar>");
            System.out.println("    Checks compatibility with the selected Java version.");
            System.out.println();
            System.out.println("  craftgate --target-java");
            System.out.println("    Guides you through selecting Java version and JAR file.");
            System.out.println();
            System.out.println("  craftgate --json <report.json> <plugin.jar>");
            System.out.println("    Saves the check results to a JSON file.");
            System.out.println();
            System.out.println("  craftgate --target-java 21 --json <report.json> <plugin.jar>");
            System.out.println("    Checks Java compatibility and writes a JSON report.");
            System.out.println();
            System.out.println("  craftgate --language");
            System.out.println("    Changes the saved language preference.");
            System.out.println();
            System.out.println("  craftgate --help");
            System.out.println("    Displays this help screen.");
            System.out.println();
            System.out.println("HOW TO FIND YOUR JAVA VERSION");
            System.out.println("  1. Open Command Prompt (CMD) from the Windows Start menu.");
            System.out.println("  2. Type java -version and press Enter.");
            System.out.println("  3. If you see 21.0.2, your major version is 21.");
            System.out.println();
            System.out.println("EXAMPLE");
            System.out.println("  craftgate --target-java 21 plugins/example.jar");
            System.out.println();
            System.out.println("Note: CraftGate does not run plugin files; it only inspects their contents.");
            System.out.println("A passing result does not guarantee that a plugin is completely safe.");
        }
    }
}
