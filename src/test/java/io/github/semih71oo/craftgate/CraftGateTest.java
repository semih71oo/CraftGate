package io.github.semih71oo.craftgate;

import org.junit.jupiter.api.Test;

import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CraftGateTest {

    @Test
    void returnsUsageErrorWhenNoJarPathIsProvided() {
        assertEquals(2, CraftGate.run(new String[0]));
    }

    @Test
    void returnsFailureWhenJarDoesNotExist() {
        assertEquals(1, CraftGate.run(new String[]{"missing-plugin.jar"}));
    }

    @Test
    void rejectsInvalidTargetJavaVersion() {
        assertEquals(2, CraftGate.run(new String[]{"--target-java", "seven", "plugin.jar"}));
        assertEquals(2, CraftGate.run(new String[]{"--target-java", "7", "plugin.jar"}));
    }

    @Test
    void acceptsTargetJavaOptionBeforeJarPath() {
        assertEquals(1, CraftGate.run(new String[]{"--target-java", "21", "missing-plugin.jar"}));
    }

    @Test
    void acceptsHelpCommand() {
        assertEquals(0, CraftGate.run(new String[]{"--help"}));
        assertEquals(0, CraftGate.run(new String[]{"--yardim"}));
    }

    @Test
    void asksForJavaVersionAndJarPathWhenTargetJavaHasNoArguments() {
        Scanner input = new Scanner("21\nmissing-plugin.jar\n");
        assertEquals(1, CraftGate.run(new String[]{"--target-java"}, input));
    }

    @Test
    void asksOnlyForJarPathWhenJavaVersionIsProvided() {
        Scanner input = new Scanner("missing-plugin.jar\n");
        assertEquals(1, CraftGate.run(new String[]{"--target-java", "21"}, input));
    }
}
