package io.github.semih71oo.craftgate;

import org.junit.jupiter.api.Test;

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
}
