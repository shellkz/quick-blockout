package quick.blockout.cli;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * A command's arguments, split by its {@link Option} list into options and positional
 * arguments. Options may come anywhere, before or after the positional arguments.
 */
public final class Arguments {

    private final List<String> positionals;
    /** Each option given, with its value; "" for a flag or an optional value left out. */
    private final Map<Option, String> given;

    private Arguments(List<String> positionals, Map<Option, String> given) {
        this.positionals = List.copyOf(positionals);
        this.given = Map.copyOf(given);
    }

    /**
     * @throws UsageException for an unknown option, a missing value, or an option given twice
     */
    public static Arguments parse(List<String> args, List<Option> options) {
        Map<String, Option> byName = new LinkedHashMap<>();
        for (Option option : options) {
            byName.put(option.name(), option);
        }
        List<String> positionals = new ArrayList<>();
        Map<Option, String> given = new LinkedHashMap<>();
        for (int i = 0; i < args.size(); i++) {
            String arg = args.get(i);
            if (!arg.startsWith("--")) {
                positionals.add(arg);
                continue;
            }
            Option option = byName.get(arg);
            if (option == null) {
                throw new UsageException("unknown option \"" + arg + "\"" + expected(options));
            }
            if (given.containsKey(option)) {
                throw new UsageException(arg + " is given twice");
            }
            String value = "";
            boolean hasNext = i + 1 < args.size();
            switch (option.kind()) {
                case FLAG -> { }
                case VALUE -> {
                    if (!hasNext) {
                        throw new UsageException(option.name() + " needs a value: " + option.syntax());
                    }
                    value = args.get(++i);
                }
                case OPTIONAL_PNG -> {
                    if (hasNext && option.acceptsOptionalValue(args.get(i + 1))) {
                        value = args.get(++i);
                    }
                }
            }
            given.put(option, value);
        }
        return new Arguments(positionals, given);
    }

    private static String expected(List<Option> options) {
        if (options.isEmpty()) {
            return " (this command takes no options)";
        }
        return " (expected " + options.stream().map(Option::syntax).collect(Collectors.joining(", ")) + ")";
    }

    /** The arguments that are not options, in order. */
    public List<String> positionals() {
        return positionals;
    }

    public boolean has(Option option) {
        return given.containsKey(option);
    }

    /** The option's value; "" for a flag, or an optional value that was left out. Null if not given. */
    public String value(Option option) {
        return given.get(option);
    }
}
