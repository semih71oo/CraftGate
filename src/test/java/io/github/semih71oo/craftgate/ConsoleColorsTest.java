package io.github.semih71oo.craftgate;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleColorsTest {
    @Test
    void disablesColorsWhenOutputIsNotInteractive() {
        assertFalse(ConsoleColors.shouldEnable(false, Map.of(), "Linux"));
        assertFalse(ConsoleColors.shouldEnable(false, Map.of("WT_SESSION", "terminal"), "Windows 10"));
    }

    @Test
    void honorsNoColorAndDumbTerminal() {
        assertFalse(ConsoleColors.shouldEnable(true, Map.of("NO_COLOR", "1"), "Linux"));
        assertFalse(ConsoleColors.shouldEnable(true, Map.of("NO_COLOR", ""), "Linux"));
        assertFalse(ConsoleColors.shouldEnable(true, Map.of("TERM", "dumb"), "Linux"));
        assertFalse(ConsoleColors.shouldEnable(true, Map.of("NO_COLOR", "1", "WT_SESSION", "terminal"), "Windows 10"));
    }

    @Test
    void enablesColorsInInteractiveUnixTerminalUnlessDisabled() {
        assertTrue(ConsoleColors.shouldEnable(true, Map.of("TERM", "xterm-256color"), "Linux"));
        assertTrue(ConsoleColors.shouldEnable(true, Map.of(), "Mac OS X"));
    }

    @Test
    void disablesColorsInPlainWindowsCommandPrompt() {
        assertFalse(ConsoleColors.shouldEnable(true, Map.of(), "Windows 10"));
        assertFalse(ConsoleColors.shouldEnable(true, Map.of("WT_SESSION", " "), "Windows 10"));
        assertFalse(ConsoleColors.shouldEnable(true, Map.of("ConEmuANSI", "OFF"), "Windows 10"));
        assertFalse(ConsoleColors.shouldEnable(true, Map.of("TERM_PROGRAM", "vscode"), "Windows 10"));
    }

    @Test
    void enablesColorsOnWindowsWhenTerminalAdvertisesAnsiSupport() {
        assertTrue(ConsoleColors.shouldEnable(true, Map.of("WT_SESSION", "terminal"), "Windows 10"));
        assertTrue(ConsoleColors.shouldEnable(true, Map.of("ANSICON", "120x30"), "Windows 10"));
        assertTrue(ConsoleColors.shouldEnable(true, Map.of("ConEmuANSI", "ON"), "Windows 10"));
    }

    @Test
    void formatsTextWithOrWithoutAnsiSequences() {
        assertEquals("CRAFTGATE", ConsoleColors.format(false, "36;1", "CRAFTGATE"));
        assertEquals("\u001B[36;1mCRAFTGATE\u001B[0m",
                ConsoleColors.format(true, "36;1", "CRAFTGATE"));
        assertEquals("", ConsoleColors.format(true, "36;1", ""));
        assertNull(ConsoleColors.format(true, "36;1", null));
    }
}
