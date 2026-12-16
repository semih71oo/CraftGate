package io.github.semih71oo.craftgate;

import java.util.Locale;
import java.util.Map;

/**
 * Small ANSI styling helper for interactive terminals.
 *
 * <p>Colors are disabled when output is redirected, {@code NO_COLOR} is set, or {@code TERM}
 * is {@code dumb}. On Windows they are enabled only for terminals that advertise ANSI support.
 */
final class ConsoleColors {
    private static final boolean ENABLED =
            shouldEnable(System.console() != null, System.getenv(), System.getProperty("os.name", ""));

    private ConsoleColors() {
    }

    static String title(String value) {
        return style("36;1", value);
    }

    static String success(String value) {
        return style("32;1", value);
    }

    static String warning(String value) {
        return style("33;1", value);
    }

    static String danger(String value) {
        return style("31;1", value);
    }

    static String severity(String severity) {
        String color = switch (severity) {
            case "INFO" -> "32";
            case "WARNING" -> "33";
            case "CRITICAL" -> "31;1";
            default -> "37";
        };
        return style(color, "[" + severity + "]");
    }

    static String status(String status, String value) {
        return switch (status) {
            case "CLEAN" -> success(value);
            case "SUSPICIOUS", "INCONCLUSIVE" -> warning(value);
            case "INVALID" -> danger(value);
            default -> value;
        };
    }

    static boolean shouldEnable(boolean interactiveTerminal, Map<String, String> environment, String osName) {
        if (!interactiveTerminal || environment.containsKey("NO_COLOR")) {
            return false;
        }

        String term = environment.get("TERM");
        if (term != null && "dumb".equalsIgnoreCase(term.trim())) {
            return false;
        }

        boolean windows = osName != null && osName.toLowerCase(Locale.ROOT).startsWith("windows");
        return !windows || windowsTerminalSupportsAnsi(environment);
    }

    private static boolean windowsTerminalSupportsAnsi(Map<String, String> environment) {
        return isPresent(environment.get("WT_SESSION"))
                || isPresent(environment.get("ANSICON"))
                || isEnabled(environment.get("ConEmuANSI"));
    }

    private static boolean isPresent(String value) {
        return value != null && !value.isBlank();
    }

    private static boolean isEnabled(String value) {
        return value != null && "ON".equalsIgnoreCase(value.trim());
    }

    static String format(boolean enabled, String code, String value) {
        if (!enabled || value == null || value.isEmpty()) {
            return value;
        }
        return "\u001B[" + code + "m" + value + "\u001B[0m";
    }

    private static String style(String code, String value) {
        return format(ENABLED, code, value);
    }
}
