package io.github.semih71oo.craftgate;

/**
 * Parses command-line options without performing console I/O.
 */
final class ArgParser {

    record Result(
            Integer targetJavaVersion,
            String jarArgument,
            String jsonArgument,
            boolean interactiveJava,
            boolean help,
            boolean invalid,
            String errorEnglish,
            String errorTurkish) {

        static Result helpResult() {
            return new Result(null, null, null, false, true, false, null, null);
        }

        static Result invalidResult() {
            return new Result(null, null, null, false, true, true, null, null);
        }

        static Result error(String english, String turkish) {
            return new Result(null, null, null, false, false, true, english, turkish);
        }

        static Result of(Integer targetJavaVersion, String jarArgument, String jsonArgument,
                         boolean interactiveJava) {
            return new Result(targetJavaVersion, jarArgument, jsonArgument,
                    interactiveJava, false, false, null, null);
        }
    }

    private ArgParser() {
    }

    static Result parse(String[] args) {
        if (args.length == 1 && ("--help".equals(args[0]) || "-h".equals(args[0])
                || "--yardim".equals(args[0]))) {
            return Result.helpResult();
        }
        if (args.length == 0) {
            return Result.invalidResult();
        }

        Integer targetJavaVersion = null;
        String jarArgument = null;
        String jsonArgument = null;
        boolean interactiveJava = false;

        for (int index = 0; index < args.length; index++) {
            String argument = args[index];
            if ("--target-java".equals(argument)) {
                if (index + 1 < args.length && !args[index + 1].startsWith("--")) {
                    try {
                        targetJavaVersion = Integer.parseInt(args[++index]);
                    } catch (NumberFormatException exception) {
                        return error("Java version must be a number. Example: 21.",
                                "Java sürümü sayı olmalıdır. Örnek: 21.");
                    }
                    if (targetJavaVersion < 8 || targetJavaVersion > 99) {
                        return error("Supported Java version range: 8-99.",
                                "Desteklenen Java sürümü aralığı: 8-99.");
                    }
                } else {
                    interactiveJava = true;
                }
            } else if ("--json".equals(argument)) {
                if (index + 1 >= args.length || args[index + 1].startsWith("--")) {
                    return error("--json requires an output file path.",
                            "--json seçeneği bir çıktı dosyası yolu gerektirir.");
                }
                jsonArgument = args[++index];
            } else if (!argument.startsWith("-") && jarArgument == null) {
                jarArgument = argument;
            } else {
                return Result.invalidResult();
            }
        }

        return Result.of(targetJavaVersion, jarArgument, jsonArgument, interactiveJava);
    }

    private static Result error(String english, String turkish) {
        return Result.error(english, turkish);
    }
}
