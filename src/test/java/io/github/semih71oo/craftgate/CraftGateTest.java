package io.github.semih71oo.craftgate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CraftGateTest {
    @TempDir
    Path tempDir;

    private Path preference() {
        return tempDir.resolve("config").resolve("language");
    }

    private int run(String[] args, String input) {
        return CraftGate.run(args, new Scanner(input), preference());
    }

    @Test
    void returnsUsageErrorWhenNoJarPathIsProvided() {
        assertEquals(2, run(new String[0], "2\n"));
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
}
