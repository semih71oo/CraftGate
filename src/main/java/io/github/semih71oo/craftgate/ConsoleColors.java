package io.github.semih71oo.craftgate;

/**
 * Small ANSI styling helper for interactive terminals.
 * Colors are disabled when output is redirected or NO_COLOR is set.
 */
final class ConsoleColors {
    private static final boolean ENABLED =
            System.console() != null && System.getenv("NO_COLOR") == null;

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

    private static String style(String code, String value) {
        if (!ENABLED || value == null || value.isEmpty()) {
            return value;
        }
        return "\u001B[" + code + "m" + value + "\u001B[0m";
    }
}
