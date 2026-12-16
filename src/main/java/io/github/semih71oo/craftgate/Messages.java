package io.github.semih71oo.craftgate;

/**
 * Centralizes bilingual console messages and validation-message localization.
 */
final class Messages {

    private Messages() {
    }

    static String text(Language language, String english, String turkish) {
        return language == Language.TURKISH ? turkish : english;
    }

    static String localize(String message, Language language) {
        if (language == Language.ENGLISH) {
            return message;
        }
        return message
                .replace("No file path was provided.", "Dosya yolu belirtilmedi.")
                .replace("The path is not a regular file.", "Belirtilen yol geçerli bir dosyayı göstermiyor.")
                .replace("The file is empty.", "Dosya boş.")
                .replace("The JAR archive can be read.", "JAR dosyası okunabiliyor.")
                .replace("The file could not be read as a valid JAR archive.", "Dosya geçerli bir JAR olarak okunamadı.")
                .replace("The JAR file path is missing or is not a regular file.", "JAR dosyasının yolu eksik veya geçerli bir dosya değil.")
                .replace("The archive contains more than one root-level plugin.yml entry.", "Arşivde birden fazla kök dizin plugin.yml dosyası var.")
                .replace("The JAR does not contain a root-level plugin.yml file.", "JAR dosyasında kök dizinde plugin.yml bulunamadı.")
                .replace("The JAR does not contain a root-level plugin.yml or paper-plugin.yml file.", "JAR dosyasının kök dizininde plugin.yml veya paper-plugin.yml bulunamadı.")
                .replace("paper-plugin.yml must contain a YAML mapping at its root.", "paper-plugin.yml dosyasının en üst seviyesi YAML eşlemesi olmalıdır.")
                .replace("paper-plugin.yml contains invalid or unsupported YAML.", "paper-plugin.yml geçersiz veya desteklenmeyen YAML içeriyor.")
                .replace("Required field 'name' in paper-plugin.yml is missing or is not a non-empty string.", "paper-plugin.yml içindeki zorunlu 'name' alanı eksik veya boş.")
                .replace("Required field 'version' in paper-plugin.yml is missing or is not a non-empty string.", "paper-plugin.yml içindeki zorunlu 'version' alanı eksik veya boş.")
                .replace("Required field 'main' in paper-plugin.yml is missing or is not a non-empty string.", "paper-plugin.yml içindeki zorunlu 'main' alanı eksik veya boş.")
                .replace("Paper dependency section names must be 'bootstrap' or 'server'.", "Paper bağımlılık bölümü 'bootstrap' veya 'server' olmalıdır.")
                .replace(" must be BEFORE, AFTER, or OMIT.", " BEFORE, AFTER veya OMIT olmalıdır.")
                .replace(" must be true or false.", " true veya false olmalıdır.")
                .replace("The JAR or its plugin.yml file could not be read.", "JAR dosyası veya plugin.yml okunamadı.")
                .replace("plugin.yml must contain a YAML mapping at its root.", "plugin.yml dosyasının en üst seviyesi YAML eşlemesi olmalıdır.")
                .replace("plugin.yml contains invalid or unsupported YAML.", "plugin.yml geçersiz veya desteklenmeyen YAML içeriyor.")
                .replace("Optional field 'api-version' must be a quoted version string such as '1.20.5'.", "'api-version' alanı '1.20.5' gibi tırnak içinde bir sürüm metni olmalıdır.")
                .replace("Field 'api-version' must be quoted unless it is a canonical unquoted numeric version such as 1.13.", "'api-version' alanı 1.13 gibi kanonik tırnaksız sayısal bir sürüm değilse tırnak içinde olmalıdır.")
                .replace("Unquoted numeric 'api-version' must use major.minor format. Quote versions with three components.", "Tırnaksız sayısal 'api-version' major.minor biçiminde olmalıdır. Üç bileşenli sürümleri tırnak içine alın.")
                .replace("Unquoted api-version '", "Tırnaksız api-version '")
                .replace("' is interpreted by YAML as '", "' YAML tarafından ' olarak yorumlanır")
                .replace("'; quote it to preserve the intended version.", "'; amaçlanan sürümü korumak için tırnak içine alın.")
                .replace("Unquoted numeric api-version is accepted for compatibility, but should be quoted to preserve the intended version.", "Tırnaksız sayısal api-version uyumluluk için kabul edildi; sürümün doğru korunması için tırnak içine alınmalıdır.")
                .replace("Field 'api-version' must use major.minor or major.minor.patch numeric format.", "'api-version' alanı major.minor veya major.minor.patch sayısal biçiminde olmalıdır.")
                .replace("Field 'api-version' must be 1.13 or newer.", "'api-version' en az 1.13 olmalıdır.")
                .replace("Required field 'name' is missing or is not a non-empty string.", "Zorunlu 'name' alanı eksik veya boş.")
                .replace("Required field 'version' is missing or is not a non-empty string.", "Zorunlu 'version' alanı eksik veya boş.")
                .replace("Required field 'main' is missing or is not a non-empty string.", "Zorunlu 'main' alanı eksik veya boş.")
                .replace(" Set name to a non-empty plugin name.", " 'name' alanına boş olmayan bir eklenti adı yazın.")
                .replace(" Set version to a non-empty plugin version.", " 'version' alanına boş olmayan bir eklenti sürümü yazın.")
                .replace(" Set main to the fully qualified Java class name, for example com.example.MyPlugin.", " 'main' alanına com.example.MyPlugin gibi tam Java sınıf adını yazın.")
                .replace(" Use a format such as depend: [CoreLib] or a multi-line YAML list.", " depend: [CoreLib] veya çok satırlı bir YAML listesi biçimi kullanın.")
                .replace("Optional field 'depend' must be a YAML list of plugin names.", "'depend' alanı eklenti adlarından oluşan bir YAML listesi olmalıdır.")
                .replace("Optional field 'softdepend' must be a YAML list of plugin names.", "'softdepend' alanı eklenti adlarından oluşan bir YAML listesi olmalıdır.")
                .replace("Optional field 'loadbefore' must be a YAML list of plugin names.", "'loadbefore' alanı eklenti adlarından oluşan bir YAML listesi olmalıdır.")
                .replace("Every entry in 'depend' must be a non-empty string.", "'depend' içindeki her öğe boş olmayan bir metin olmalıdır.")
                .replace("Every entry in 'softdepend' must be a non-empty string.", "'softdepend' içindeki her öğe boş olmayan bir metin olmalıdır.")
                .replace("Every entry in 'loadbefore' must be a non-empty string.", "'loadbefore' içindeki her öğe boş olmayan bir metin olmalıdır.")
                .replace("Plugin '", "Eklenti '")
                .replace("Duplicate plugin name '", "Tekrarlanan eklenti adı '")
                .replace(" in 'depend'.", " 'depend' alanında.")
                .replace(" in 'softdepend'.", " 'softdepend' alanında.")
                .replace(" in 'loadbefore'.", " 'loadbefore' alanında.")
                .replace(" cannot list itself in 'depend'.", " kendisini 'depend' içinde listeleyemez.")
                .replace(" cannot list itself in 'softdepend'.", " kendisini 'softdepend' içinde listeleyemez.")
                .replace(" cannot list itself in 'loadbefore'.", " kendisini 'loadbefore' içinde listeleyemez.")
                .replace(" cannot be listed in both 'depend' and 'softdepend'.", " hem 'depend' hem 'softdepend' içinde listelenemez.")
                .replace("A valid plugin.yml main field is required for this check.", "Bu kontrol için plugin.yml içinde geçerli bir main alanı gerekli.")
                .replace("The plugin.yml main field is not a valid fully qualified class name.", "plugin.yml içindeki main alanı geçerli bir tam sınıf adı değil.")
                .replace("The declared main class was not found in the JAR: ", "Belirtilen ana sınıf JAR içinde bulunamadı: ")
                .replace("The declared main class exists in the JAR.", "Belirtilen ana sınıf JAR içinde mevcut.")
                .replace("The JAR could not be read while checking the main class.", "Ana sınıf kontrol edilirken JAR okunamadı.")
                .replace("A valid declared main class is required for this check.", "Bu kontrol için geçerli bir ana sınıf tanımı gerekli.")
                .replace("Invalid or incomplete Java class-file header found in ", "Geçersiz veya eksik Java sınıf başlığı bulundu: ")
                .replace("Unsupported class-file version ", "Desteklenmeyen sınıf dosyası sürümü: ")
                .replace("No root-level Java class files were found in the plugin JAR.", "Eklenti JAR dosyasında kök dizinde Java sınıfı bulunamadı.")
                .replace("Class-file bytecode could not be read from the plugin JAR.", "Java bytecode bilgisi JAR dosyasından okunamadı.")
                .replace("The highest root-level class version is ", "Kök dizindeki en yüksek sınıf sürümü: ")
                .replace("The plugin bytecode is compatible with the selected Java ", "Eklentinin bytecode sürümü seçilen Java sürümüyle uyumlu: ")
                .replace("The plugin bytecode requires Java ", "Eklenti Java sürümü gerektiriyor: ")
                .replace(", but the selected target is Java ", ", ancak seçilen hedef Java sürümü: ")
                .replace("Skipped because the JAR archive is not readable.", "JAR okunamadığı için bu kontrol atlandı.")
                .replace("Skipped because plugin.yml metadata is not valid.", "plugin.yml bilgileri geçerli olmadığı için bu kontrol atlandı.")
                .replace("The JAR file path is missing or is not a regular file.", "JAR dosyasının yolu eksik veya geçerli bir dosya değil.");
    }
}
