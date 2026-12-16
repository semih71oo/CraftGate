package io.github.semih71oo.craftgate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArgParserTest {

    @Test
    void parsesTargetJavaAndJarPath() {
        ArgParser.Result result = ArgParser.parse(
                new String[]{"--target-java", "21", "plugins/example.jar"});

        assertEquals(21, result.targetJavaVersion());
        assertEquals("plugins/example.jar", result.jarArgument());
        assertEquals(false, result.invalid());
    }

    @Test
    void parsesJsonOutputPath() {
        ArgParser.Result result = ArgParser.parse(
                new String[]{"--json", "reports/result.json", "plugins/example.jar"});

        assertEquals("reports/result.json", result.jsonArgument());
        assertEquals("plugins/example.jar", result.jarArgument());
    }

    @Test
    void keepsInteractiveTargetJavaMode() {
        ArgParser.Result result = ArgParser.parse(new String[]{"--target-java"});

        assertTrue(result.interactiveJava());
        assertEquals(null, result.targetJavaVersion());
    }

    @Test
    void rejectsOutOfRangeJavaVersion() {
        ArgParser.Result result = ArgParser.parse(
                new String[]{"--target-java", "7", "plugins/example.jar"});

        assertEquals(true, result.invalid());
        assertTrue(result.errorEnglish().contains("8-99"));
    }

    @Test
    void rejectsJsonOptionWithoutOutputPath() {
        ArgParser.Result result = ArgParser.parse(
                new String[]{"--json"});

        assertEquals(true, result.invalid());
        assertTrue(result.errorEnglish().contains("--json"));
    }

    @Test
    void recognizesHelpWithoutTreatingItAsInvalid() {
        ArgParser.Result result = ArgParser.parse(new String[]{"--help"});

        assertTrue(result.help());
        assertEquals(false, result.invalid());
    }

    @Test
    void recognizesShortAndTurkishHelpFlags() {
        for (String flag : new String[]{"-h", "--yardim"}) {
            ArgParser.Result result = ArgParser.parse(new String[]{flag});

            assertTrue(result.help());
            assertEquals(false, result.invalid());
        }
    }

    @Test
    void treatsMissingArgumentsAsInvalidUsageThatShowsHelp() {
        ArgParser.Result result = ArgParser.parse(new String[0]);

        assertTrue(result.help());
        assertTrue(result.invalid());
    }

    @Test
    void rejectsUnknownOptionsAndExtraHelpArguments() {
        for (String[] args : new String[][]{{"--bogus"}, {"--help", "plugin.jar"}}) {
            ArgParser.Result result = ArgParser.parse(args);

            assertTrue(result.invalid());
        }
    }
}
