package io.github.semih71oo.craftgate;

import org.junit.jupiter.api.Test;

import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CraftGateTest {

    @Test
    void returnsUsageErrorWhenNoJarPathIsProvided() {
        assertEquals(2, CraftGate.run(new String[0], new Scanner("2\n")));
    }

    @Test
    void returnsFailureWhenJarDoesNotExist() {
        assertEquals(1, CraftGate.run(new String[]{"missing-plugin.jar"}, new Scanner("2\n")));
    }

    @Test
    void rejectsInvalidTargetJavaVersion() {
        assertEquals(2, CraftGate.run(new String[]{"--target-java", "seven", "plugin.jar"},
                new Scanner("2\n")));
        assertEquals(2, CraftGate.run(new String[]{"--target-java", "7", "plugin.jar"},
                new Scanner("2\n")));
    }

    @Test
    void acceptsTargetJavaOptionBeforeJarPath() {
        assertEquals(1, CraftGate.run(new String[]{"--target-java", "21", "missing-plugin.jar"},
                new Scanner("1\n")));
    }

    @Test
    void acceptsHelpCommandInSelectedLanguage() {
        assertEquals(0, CraftGate.run(new String[]{"--help"}, new Scanner("2\n")));
        assertEquals(0, CraftGate.run(new String[]{"--yardim"}, new Scanner("1\n")));
    }

    @Test
    void asksForJavaVersionAndJarPathWhenTargetJavaHasNoArguments() {
        Scanner input = new Scanner("2\n21\nmissing-plugin.jar\n");
        assertEquals(1, CraftGate.run(new String[]{"--target-java"}, input));
    }

    @Test
    void asksOnlyForJarPathWhenJavaVersionIsProvided() {
        Scanner input = new Scanner("1\nmissing-plugin.jar\n");
        assertEquals(1, CraftGate.run(new String[]{"--target-java", "21"}, input));
    }

    @Test
    void defaultsToEnglishWhenNoInteractiveInputIsAvailable() {
        assertEquals(2, CraftGate.run(new String[0], new Scanner("")));
    }
}
