package quick.blockout.cli;

import java.util.Locale;

/**
 * One {@code --option} a {@link Command} accepts. A command lists its options once, in
 * {@link Command#options()}; the help text ({@link CommandHelp}) and the argument parser
 * ({@link Arguments}) both read that list, so they cannot drift apart.
 *
 * @param name        such as {@code "--ppu"}
 * @param value       placeholder for the value in help text, such as {@code "<n>"};
 *                    empty for a {@link Kind#FLAG}
 * @param kind        what may follow the name
 * @param description what the option does, for the help text
 */
public record Option(String name, String value, Kind kind, String description) {

    /** What may follow the option's name on the command line. */
    public enum Kind {
        /** Nothing: the option is on or off, such as {@code --sheet}. */
        FLAG,
        /** A value that must be there, such as {@code --ppu 48}. */
        VALUE,
        /**
         * An optional {@code .png} file, such as {@code --preview} or
         * {@code --preview out.png}. The next argument is taken only if it ends in
         * {@code .png}, so it is never mistaken for a positional argument.
         */
        OPTIONAL_PNG
    }

    public Option {
        if (!name.startsWith("--")) {
            throw new IllegalArgumentException("option names start with --: " + name);
        }
    }

    public static Option flag(String name, String description) {
        return new Option(name, "", Kind.FLAG, description);
    }

    public static Option value(String name, String value, String description) {
        return new Option(name, value, Kind.VALUE, description);
    }

    public static Option optionalPng(String name, String value, String description) {
        return new Option(name, value, Kind.OPTIONAL_PNG, description);
    }

    /** How the option is written in help text: {@code --sheet}, {@code --ppu <n>}, {@code --preview [file.png]}. */
    public String syntax() {
        return switch (kind) {
            case FLAG -> name;
            case VALUE -> name + " " + value;
            case OPTIONAL_PNG -> name + " [" + value + "]";
        };
    }

    /** Whether {@code arg} can be this option's optional value. */
    boolean acceptsOptionalValue(String arg) {
        return kind == Kind.OPTIONAL_PNG && arg.toLowerCase(Locale.ROOT).endsWith(".png");
    }
}
