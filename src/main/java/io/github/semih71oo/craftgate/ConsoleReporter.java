package io.github.semih71oo.craftgate;

import io.github.semih71oo.craftgate.validation.PluginValidationReport;
import io.github.semih71oo.craftgate.validation.PluginDescriptor;

import java.nio.file.Path;
import io.github.semih71oo.craftgate.validation.SuspiciousApiScanResult;
import io.github.semih71oo.craftgate.validation.SeveritySummary;

import java.util.Scanner;

/**
 * Owns human-readable console output so the CLI coordinator stays focused on flow.
 */
final class ConsoleReporter {

    private ConsoleReporter() {
    }

    static void printSuspiciousApiScan(Language language, PluginValidationReport report) {
            var scan = report.suspiciousApiScan();
            if (scan.status() == SuspiciousApiScanResult.Status.SKIPPED) {
                return;
            }
            String label = Messages.text(language, "Suspicious API scan", "Şüpheli API taraması");
            String status = switch (scan.status()) {
                case CLEAN -> Messages.text(language, "CLEAN - no medium- or high-severity indicators found", "CLEAN - orta veya yüksek önem seviyeli gösterge bulunmadı");
                case SUSPICIOUS -> Messages.text(language, "REVIEW REQUIRED - medium/high-severity indicators found", "İNCELEME GEREKLİ - orta/yüksek önem seviyeli göstergeler bulundu");
                case INCONCLUSIVE -> Messages.text(language, "INCONCLUSIVE - scan could not finish", "TAMAMLANAMADI - tarama kesin sonuca ulaşmadı");
                case SKIPPED -> "";
            };
            String severity = switch (scan.status()) {
                case CLEAN -> "INFO";
                case SUSPICIOUS -> scan.highestSeverity().name();
                case INCONCLUSIVE -> "WARNING";
                case SKIPPED -> "INFO";
            };
            System.out.println(ConsoleColors.severity(severity) + " " + label + ": " + ConsoleColors.status(scan.status().name(), status));
            System.out.println("  " + scan.message());
            System.out.println("  " + (Messages.text(language, "Classes inspected: ", "İncelenen sınıf sayısı: "))
                    + scan.scannedClasses());
            for (var finding : scan.findings()) {
                System.out.println("  - [" + finding.severity() + "] [" + finding.ruleId() + "] "
                        + finding.category() + " | " + finding.classEntry() + " | " + finding.evidence());
                System.out.println("    " + finding.explanation());
            }
            if (!scan.findings().isEmpty()) {
                System.out.println("  " + (Messages.text(language, "Note: These indicators alone are not proof of malware.", "Not: Bu göstergeler tek başına zararlı yazılım kanıtı değildir.")));
            }
        }
    
    static void printSeveritySummary(Language language, PluginValidationReport report) {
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
    
    static void printCheck(Language language, String name, boolean passed, String message) {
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
            System.out.println(ConsoleColors.severity(severity) + " " + name + ": " + message);
        }
    
    static void printHelp(Language language) {
            System.out.println(ConsoleColors.title("=============================================="));
            System.out.println(ConsoleColors.title("                  CRAFTGATE"));
            System.out.println(ConsoleColors.title("=============================================="));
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
    
    static Language chooseLanguage(Scanner input) {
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
    
    static Integer askForJavaVersion(Scanner input, Language language) {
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
    
    static String askForJarPath(Scanner input, Language language) {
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
    
    static void printStart(Language language, Path jarPath, Integer targetJavaVersion) {
        System.out.println(Messages.text(language, "CraftGate - Paper plugin checker", "CraftGate - Paper eklenti kontrol aracı"));
        System.out.println(Messages.text(language, "Inspecting file: ", "Kontrol edilen dosya: ")
                + jarPath.toAbsolutePath().normalize());
        if (targetJavaVersion != null) {
            System.out.println(Messages.text(language, "Target server Java version: ", "Hedef sunucu Java sürümü: ")
                    + targetJavaVersion);
        }
        System.out.println();
    }

    static void printJsonSaved(Language language, Path jsonPath) {
        System.out.println(Messages.text(language, "JSON report saved: ", "JSON raporu kaydedildi: ") + jsonPath);
    }

    static void printPluginWarnings(Language language, java.util.List<String> warnings) {
        for (String warning : warnings) {
            System.out.println("[WARNING] api-version: " + Messages.text(language, warning,
                    "Tırnaksız sayısal api-version uyumluluk için kabul edildi; sürümün yanlış yorumlanmaması için tırnak içine alın."));
        }
    }

    static void printPluginDescriptor(Language language, PluginDescriptor descriptor) {
        if (descriptor == null) {
            return;
        }
        System.out.println("  " + Messages.text(language, "Plugin name: ", "Eklenti adı: ") + descriptor.name());
        System.out.println("  " + Messages.text(language, "Version: ", "Sürüm: ") + descriptor.version());
        System.out.println("  " + Messages.text(language, "Main class: ", "Ana sınıf: ") + descriptor.main());
        if (descriptor.apiVersion() != null) {
            System.out.println("  " + Messages.text(language, "Paper API version: ", "Paper API sürümü: ")
                    + descriptor.apiVersion());
        } else {
            System.out.println("  " + Messages.text(language,
                    "[INFO] api-version is not specified; Paper may load this as a legacy plugin.",
                    "[INFO] api-version belirtilmemiş; Paper eklentiyi eski (legacy) biçimde yükleyebilir."));
        }
        if (!descriptor.depend().isEmpty()) {
            System.out.println("  " + Messages.text(language, "Required dependencies: ", "Zorunlu bağımlılıklar: ")
                    + String.join(", ", descriptor.depend()));
        }
        if (!descriptor.softdepend().isEmpty()) {
            System.out.println("  " + Messages.text(language, "Optional dependencies: ", "İsteğe bağlı bağımlılıklar: ")
                    + String.join(", ", descriptor.softdepend()));
        }
        if (!descriptor.loadbefore().isEmpty()) {
            System.out.println("  " + Messages.text(language, "Load before: ", "Önce yüklenmesi gerekenler: ")
                    + String.join(", ", descriptor.loadbefore()));
        }
        if (descriptor.bootstrapper() != null) {
            System.out.println("  " + Messages.text(language, "Bootstrapper: ", "Bootstrapper sınıfı: ")
                    + descriptor.bootstrapper());
        }
        if (descriptor.loader() != null) {
            System.out.println("  " + Messages.text(language, "Plugin loader: ", "Eklenti yükleyicisi: ")
                    + descriptor.loader());
        }
        for (var dependency : descriptor.paperDependencies()) {
            System.out.println("  " + Messages.text(language, "Paper dependency: ", "Paper bağımlılığı: ")
                    + dependency.name() + " [" + dependency.section() + ", load=" + dependency.load()
                    + ", required=" + dependency.required()
                    + ", join-classpath=" + dependency.joinClasspath() + "]");
        }
    }

    static int printFinalResult(Language language, PluginValidationReport report) {
        System.out.println();
        if (report.valid()) {
            if (report.suspiciousApiScan().status() == SuspiciousApiScanResult.Status.SUSPICIOUS
                    || report.suspiciousApiScan().status() == SuspiciousApiScanResult.Status.INCONCLUSIVE) {
                System.out.println(ConsoleColors.warning(Messages.text(language,
                        "RESULT: BASE CHECKS PASS - Review the security scan findings separately.",
                        "SONUÇ: TEMEL KONTROLLER BAŞARILI - Güvenlik taramasındaki bulguları ayrıca inceleyin.")));
            } else {
                System.out.println(ConsoleColors.success(Messages.text(language,
                        "RESULT: PASS - No issues were found by the current checks.",
                        "SONUÇ: BAŞARILI - Mevcut kontrollerde sorun bulunmadı.")));
            }
            return 0;
        }
        System.out.println(ConsoleColors.danger(Messages.text(language,
                "RESULT: FAIL - Review the findings above.",
                "SONUÇ: BAŞARISIZ - Yukarıdaki bulguları inceleyin.")));
        return 1;
    }

    static void printLanguageSaved(Language language) {
        System.out.println(Messages.text(language, "Language preference saved.", "Dil tercihi kaydedildi."));
    }

    static void printLanguageSaveFailure() {
        System.err.println("Could not save language preference. / Dil tercihi kaydedilemedi.");
    }

    static void error(Language language, String english, String turkish) {
        System.err.println(Messages.text(language, english, turkish));
    }

}
