package io.github.semih71oo.craftgate;

import io.github.semih71oo.craftgate.validation.PluginDescriptor;
import io.github.semih71oo.craftgate.validation.PluginValidationReport;
import io.github.semih71oo.craftgate.validation.PluginValidator;
import io.github.semih71oo.craftgate.validation.PluginYmlResult;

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
        if (args.length == 1 && ("--help".equals(args[0]) || "-h".equals(args[0])
                || "--yardim".equals(args[0]))) {
            printHelp();
            return 0;
        }

        Integer targetJavaVersion = null;
        String jarArgument = null;

        if (args.length == 1 && !args[0].isBlank() && !args[0].startsWith("-")) {
            jarArgument = args[0];
        } else if (args.length >= 1 && "--target-java".equals(args[0]) && args.length <= 3) {
            int versionIndex = 1;
            if (args.length >= 2) {
                try {
                    targetJavaVersion = Integer.parseInt(args[1]);
                } catch (NumberFormatException exception) {
                    System.err.println("Java sürümü sayı olmalıdır. Örnek: 21");
                    return 2;
                }
                if (targetJavaVersion < 8 || targetJavaVersion > 99) {
                    System.err.println("Desteklenen Java sürümü aralığı: 8-99.");
                    return 2;
                }
                versionIndex = 2;
            } else {
                targetJavaVersion = askForJavaVersion(input);
                if (targetJavaVersion == null) {
                    return 2;
                }
            }

            if (args.length > versionIndex) {
                jarArgument = args[versionIndex];
            } else {
                jarArgument = askForJarPath(input);
                if (jarArgument == null) {
                    return 2;
                }
            }
        } else {
            printHelp();
            return 2;
        }

        Path jarPath;
        try {
            jarPath = Path.of(jarArgument);
        } catch (RuntimeException exception) {
            System.err.println("Dosya yolu geçersiz: " + jarArgument);
            return 2;
        }

        System.out.println("CraftGate - Paper eklenti kontrol aracı");
        System.out.println("Kontrol edilen dosya: " + jarPath.toAbsolutePath().normalize());
        if (targetJavaVersion != null) {
            System.out.println("Hedef sunucu Java sürümü: " + targetJavaVersion);
        }
        System.out.println();

        PluginValidationReport report = PluginValidator.validate(jarPath, targetJavaVersion);

        printCheck("JAR dosyası", report.jar().readable(), report.jar().message());

        PluginYmlResult pluginYml = report.pluginYml();
        printCheck("plugin.yml", pluginYml.valid(),
                pluginYml.valid() ? "Gerekli bilgiler doğru." : String.join(" ", pluginYml.errors()));

        PluginDescriptor descriptor = pluginYml.descriptor();
        if (descriptor != null) {
            System.out.println("  Eklenti adı: " + descriptor.name());
            System.out.println("  Sürüm: " + descriptor.version());
            System.out.println("  Ana sınıf: " + descriptor.main());
        }

        printCheck("Ana sınıf", report.mainClass().found(), report.mainClass().message());
        printCheck("Java bytecode sürümü", report.bytecodeVersion().readable(),
                report.bytecodeVersion().message());
        if (report.bytecodeVersion().targetCompatibilityMessage() != null) {
            printCheck("Hedef Java uyumluluğu",
                    Boolean.TRUE.equals(report.bytecodeVersion().compatibleWithTarget()),
                    report.bytecodeVersion().targetCompatibilityMessage());
        }

        System.out.println();
        if (report.valid()) {
            System.out.println("SONUÇ: BAŞARILI - Mevcut kontrollerde sorun bulunmadı.");
            return 0;
        }

        System.out.println("SONUÇ: BAŞARISIZ - Yukarıdaki bulguları inceleyin.");
        return 1;
    }

    private static Integer askForJavaVersion(Scanner input) {
        System.out.println("Hedef Java sürümünüzü öğrenelim.");
        System.out.println("Windows'ta Başlat menüsüne CMD yazıp Komut İstemi'ni açın.");
        System.out.println("Açılan pencereye java -version yazıp Enter'a basın.");
        System.out.println("Örneğin çıktıda 21.0.2 görüyorsanız sürümünüz 21'dir.");
        System.out.print("Sunucunuzun Java ana sürümünü girin (ör. 21): ");

        if (!input.hasNextLine()) {
            System.err.println("Girdi alınamadı.");
            return null;
        }
        String value = input.nextLine().trim();
        try {
            int version = Integer.parseInt(value);
            if (version >= 8 && version <= 99) {
                return version;
            }
        } catch (NumberFormatException ignored) {
            // Show a helpful message below.
        }
        System.err.println("Geçersiz sürüm. Lütfen 8-99 arasında bir sayı girin.");
        return null;
    }

    private static String askForJarPath(Scanner input) {
        System.out.println();
        System.out.println("Şimdi kontrol etmek istediğiniz eklentinin .jar dosyasını belirtin.");
        System.out.println("İpucu: Dosyayı CMD penceresine sürükleyip bırakabilirsiniz.");
        System.out.print("JAR dosyasının yolu: ");
        if (!input.hasNextLine()) {
            System.err.println("Dosya yolu alınamadı.");
            return null;
        }
        String path = input.nextLine().trim();
        if (path.length() >= 2 && path.startsWith("\"") && path.endsWith("\"")) {
            path = path.substring(1, path.length() - 1);
        }
        if (path.isBlank()) {
            System.err.println("Dosya yolu boş bırakılamaz.");
            return null;
        }
        return path;
    }

    private static void printCheck(String name, boolean passed, String message) {
        System.out.println("[" + (passed ? "BAŞARILI" : "SORUN") + "] " + name + ": " + message);
    }

    private static void printHelp() {
        System.out.println("==============================================");
        System.out.println("                  CRAFTGATE");
        System.out.println("       Minecraft Paper eklenti kontrol aracı");
        System.out.println("==============================================");
        System.out.println();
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
        System.out.println("  craftgate --help  (veya --yardim)");
        System.out.println("    Bu yardım ekranını gösterir.");
        System.out.println();
        System.out.println("JAVA SÜRÜMÜNÜ NASIL ÖĞRENİRSİNİZ?");
        System.out.println("  1. Windows Başlat menüsünde CMD aratıp açın.");
        System.out.println("  2. java -version komutunu yazıp Enter'a basın.");
        System.out.println("  3. 21.0.2 gibi bir çıktı görürseniz ana sürüm 21'dir.");
        System.out.println();
        System.out.println("ÖRNEK");
        System.out.println("  craftgate --target-java 21 plugins\ornek.jar");
        System.out.println();
        System.out.println("Not: CraftGate eklenti dosyasını çalıştırmaz. Kontroller");
        System.out.println("dosyanın içeriğini okuyarak yapılır; sonuç güvenlik garantisi değildir.");
    }
}
