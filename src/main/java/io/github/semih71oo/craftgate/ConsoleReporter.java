package io.github.semih71oo.craftgate;

import io.github.semih71oo.craftgate.validation.PluginValidationReport;
import io.github.semih71oo.craftgate.validation.SeveritySummary;

/**
 * Owns human-readable console output so the CLI coordinator stays focused on flow.
 */
final class ConsoleReporter {

    private ConsoleReporter() {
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
