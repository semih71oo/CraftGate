package io.github.semih71oo.craftgate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CraftGateTest {
    @TempDir
    Path tempDir;

    private Path preference() {
        return tempDir.resolve("config").resolve("language");
    }

    private String stripAnsi(String value) {
        return value.replaceAll("\u001B\\[[0-9;]*m", "");
    }

    private int run(String[] args, String input) {
        return CraftGate.run(args, new Scanner(input), preference());
    }

    @Test
    void returnsUsageErrorWhenNoJarPathIsProvided() {
        assertEquals(2, run(new String[0], "2\n"));
    }

    private record Captured(int exitCode, String stdout, String stderr) {
    }

    private Captured runCaptured(String[] args, String input) {
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(out, true, StandardCharsets.UTF_8));
            System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
            int exitCode = run(args, input);
            return new Captured(exitCode, out.toString(StandardCharsets.UTF_8),
                    err.toString(StandardCharsets.UTF_8));
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
    }

    @Test
    void helpAliasesPrintHelpAndExitSuccessfully() {
        for (String flag : new String[]{"--help", "-h", "--yardim"}) {
            Captured result = runCaptured(new String[]{flag}, "1\n");
            assertEquals(0, result.exitCode());
            assertTrue(result.stdout().contains("COMMANDS"));
            assertEquals("", result.stderr());
        }
    }

    @Test
    void noArgumentsShowHelpAndReturnUsageError() {
        Captured result = runCaptured(new String[0], "1\n");
        assertEquals(2, result.exitCode());
        assertTrue(result.stdout().contains("COMMANDS"));
    }

    @Test
    void unknownOptionShowsHelpAndReturnsUsageError() {
        Captured result = runCaptured(new String[]{"--bogus"}, "1\n");
        assertEquals(2, result.exitCode());
        assertTrue(result.stdout().contains("COMMANDS"));
    }

    @Test
    void helpWithExtraArgumentsIsAUsageError() {
        assertEquals(2, run(new String[]{"--help", "plugin.jar"}, "1\n"));
    }

    @Test
    void capturedNonInteractiveOutputContainsNoAnsiEscapeSequences() {
        Captured result = runCaptured(new String[]{"--help"}, "1\n");
        assertEquals(0, result.exitCode());
        assertTrue(!result.stdout().contains("\u001B"));
    }

    @Test
    void returnsFailureWhenJarDoesNotExist() {
        assertEquals(1, run(new String[]{"missing-plugin.jar"}, "2\n"));
    }

    @Test
    void rejectsInvalidTargetJavaVersion() {
        assertEquals(2, run(new String[]{"--target-java", "seven", "plugin.jar"}, "2\n"));
        assertEquals(2, run(new String[]{"--target-java", "7", "plugin.jar"}, "2\n"));
    }

    @Test
    void acceptsTargetJavaOptionBeforeJarPath() {
        assertEquals(1, run(new String[]{"--target-java", "21", "missing-plugin.jar"}, "1\n"));
    }

    @Test
    void acceptsHelpCommandInSelectedLanguage() {
        assertEquals(0, run(new String[]{"--help"}, "2\n"));
        assertEquals(0, run(new String[]{"--yardim"}, "1\n"));
    }

    @Test
    void asksForJavaVersionAndJarPathWhenTargetJavaHasNoArguments() {
        assertEquals(1, run(new String[]{"--target-java"}, "2\n21\nmissing-plugin.jar\n"));
    }

    @Test
    void asksOnlyForJarPathWhenJavaVersionIsProvided() {
        assertEquals(1, run(new String[]{"--target-java", "21"}, "1\nmissing-plugin.jar\n"));
    }

    @Test
    void defaultsToEnglishWhenNoInteractiveInputIsAvailable() {
        assertEquals(2, run(new String[0], ""));
    }

    @Test
    void remembersSelectedLanguageAndCanChangeItWithLanguageCommand() throws Exception {
        Path preference = preference();
        assertEquals(2, CraftGate.run(new String[0], new Scanner("2\n"), preference));
        assertEquals("TURKISH", Files.readString(preference));

        assertEquals(0, CraftGate.run(new String[]{"--language"}, new Scanner("1\n"), preference));
        assertEquals("ENGLISH", Files.readString(preference));

        assertEquals(2, CraftGate.run(new String[0], new Scanner(""), preference));
    }

    @Test
    void showsJsonCommandsInBothLocalizedHelpScreens() throws Exception {
        PrintStream originalOut = System.out;
        ByteArrayOutputStream englishBytes = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(englishBytes, true, StandardCharsets.UTF_8));
            assertEquals(0, run(new String[]{"--help"}, "1\n"));
        } finally {
            System.setOut(originalOut);
        }

        Files.deleteIfExists(preference());
        ByteArrayOutputStream turkishBytes = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(turkishBytes, true, StandardCharsets.UTF_8));
            assertEquals(0, run(new String[]{"--help"}, "2\n"));
        } finally {
            System.setOut(originalOut);
        }

        String english = englishBytes.toString(StandardCharsets.UTF_8);
        String turkish = turkishBytes.toString(StandardCharsets.UTF_8);
        assertTrue(english.contains("craftgate --json <report.json> <plugin.jar>"));
        assertTrue(turkish.contains("craftgate --json <rapor.json> <eklenti.jar>"));
        assertTrue(!turkish.contains("Saves the check results to a JSON file."));
    }

    @Test
    void printsSeveritySummaryInTheSelectedLanguage() {
        PrintStream originalOut = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
            assertEquals(1, run(new String[]{"missing-plugin.jar"}, "1\n"));
        } finally {
            System.setOut(originalOut);
        }

        String text = output.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Severity summary:"));
        assertTrue(text.contains("CRITICAL:"));
        assertTrue(text.contains("WARNING:"));
        assertTrue(text.contains("INFO:"));
        assertTrue(text.contains("CRITICAL: 3 | WARNING: 1 | INFO: 0"));
    }

    @Test
    void localizesFieldSpecificPluginYmlGuidance() throws Exception {
        Path jar = tempDir.resolve("missing-fields.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("plugin.yml"));
            output.write("name: ExamplePlugin\n".getBytes(StandardCharsets.UTF_8));
            output.closeEntry();
        }

        PrintStream originalOut = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
            assertEquals(1, run(new String[]{jar.toString()}, "2\n"));
        } finally {
            System.setOut(originalOut);
        }

        String text = output.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("'version' alanına boş olmayan bir eklenti sürümü yazın."));
        assertTrue(text.contains("'main' alanına com.example.MyPlugin gibi tam Java sınıf adını yazın."));
        assertTrue(!text.contains("Set version to a non-empty plugin version."));
    }

    @Test
    void writesJsonReportWhenRequested() throws Exception {
        Path report = tempDir.resolve("reports").resolve("result.json");

        assertEquals(1, run(new String[]{"--json", report.toString(), "missing-plugin.jar"}, "1\n"));

        String json = Files.readString(report);
        assertTrue(json.contains("\"schemaVersion\": 1"));
        assertTrue(json.contains("\"result\": \"FAIL\""));
        assertTrue(json.contains("\"id\": \"jar_archive\""));
        assertTrue(json.contains("\"limitations\": ["));
    }

    @Test
    void rejectsJsonReportPathThatWouldOverwriteJar() {
        Path samePath = tempDir.resolve("plugin.jar");
        assertEquals(2, run(new String[]{"--json", samePath.toString(), samePath.toString()}, "1\n"));
    }


    @Test
    void rejectsJsonReportSymlinkThatPointsToJar() throws Exception {
        Path jar = tempDir.resolve("plugin.jar");
        Path reportLink = tempDir.resolve("report.json");
        Files.writeString(jar, "original JAR contents");
        Files.createSymbolicLink(reportLink, jar);

        assertEquals(2, run(new String[]{"--json", reportLink.toString(), jar.toString()}, "1\n"));
        assertEquals("original JAR contents", Files.readString(jar));
    }

    @Test
    void rejectsDanglingJsonReportSymlink() throws Exception {
        Path missingJar = tempDir.resolve("not-created.jar");
        Path reportLink = tempDir.resolve("report.json");
        Files.createSymbolicLink(reportLink, missingJar);

        assertEquals(2, run(new String[]{"--json", reportLink.toString(), missingJar.toString()}, "1\n"));
        assertTrue(!Files.exists(missingJar));
    }

    @Test
    void printsCleanSecurityScanForValidPlugin() throws Exception {
        Path jar = createValidPluginJar(false);
        PrintStream originalOut = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
            assertEquals(0, run(new String[]{jar.toString()}, "1\n"));
        } finally {
            System.setOut(originalOut);
        }

        String text = stripAnsi(output.toString(StandardCharsets.UTF_8));
        assertTrue(text.contains("Suspicious API scan: CLEAN - no medium- or high-severity indicators found"));
        assertTrue(text.contains("RESULT: PASS"));
    }

    @Test
    void printsSecurityReviewForSuspiciousPluginWithoutCallingItMalware() throws Exception {
        Path jar = createValidPluginJar(true);
        PrintStream originalOut = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
            assertEquals(0, run(new String[]{jar.toString()}, "1\n"));
        } finally {
            System.setOut(originalOut);
        }

        String text = stripAnsi(output.toString(StandardCharsets.UTF_8));
        assertTrue(text.contains("[MEDIUM] Suspicious API scan: REVIEW REQUIRED - medium/high-severity indicators found"));
        assertTrue(text.contains("[MEDIUM] [SUSPICIOUS_RESOURCE_NAME]"));
        assertTrue(text.contains("not proof of malware"));
        assertTrue(text.contains("RESULT: BASE CHECKS PASS"));
        assertTrue(!text.contains("MALWARE DETECTED"));
    }

    private Path createValidPluginJar(boolean suspiciousResource) throws Exception {
        Path jar = tempDir.resolve("valid-plugin-" + System.nanoTime() + ".jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("plugin.yml"));
            output.write(("name: ExamplePlugin\nversion: 1.0.0\nmain: com.example.Plugin\n")
                    .getBytes(StandardCharsets.UTF_8));
            output.closeEntry();

            output.putNextEntry(new JarEntry("com/example/Plugin.class"));
            output.write(new byte[]{
                    (byte) 0xCA, (byte) 0xFE, (byte) 0xBA, (byte) 0xBE,
                    0, 0, 0, 65, 0, 1
            });
            output.closeEntry();

            if (suspiciousResource) {
                output.putNextEntry(new JarEntry("assets/backdoor.dat"));
                output.write(new byte[]{1, 2, 3});
                output.closeEntry();
            }
        }
        return jar;
    }
}
