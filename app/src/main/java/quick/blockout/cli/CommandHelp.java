package quick.blockout.cli;

import java.util.List;

/**
 * Help text for commands, built from what each {@link Command} says about itself: its
 * name, arguments, summary and {@link Option}s. {@link Cli}'s usage message and
 * {@link ExplainCommand}'s COMMANDS section both use it, so a new option shows up in both.
 */
public final class CommandHelp {

    private static final int WIDTH = 84;

    private CommandHelp() {
    }

    /** {@code quick-blockout build <sprite|obj|gltf> <model.json> [out] [--sheet] ...} */
    public static String usageLine(Command command) {
        StringBuilder sb = new StringBuilder(Cli.PROGRAM).append(' ').append(command.name());
        if (!command.arguments().isEmpty()) {
            sb.append(' ').append(command.arguments());
        }
        for (Option option : command.options()) {
            sb.append(" [").append(option.syntax()).append(']');
        }
        return sb.toString();
    }

    /** Every command's usage line and summary, each option under it with its description. */
    public static String describe(List<Command> commands) {
        StringBuilder sb = new StringBuilder();
        for (Command command : commands) {
            sb.append("  ").append(usageLine(command)).append('\n');
            wrap(sb, command.summary(), "      ");
            for (Option option : command.options()) {
                sb.append("      ").append(option.syntax()).append('\n');
                wrap(sb, option.description(), "          ");
            }
        }
        return sb.toString();
    }

    /** Appends {@code text} word-wrapped to {@link #WIDTH}, each line starting with {@code indent}. */
    private static void wrap(StringBuilder sb, String text, String indent) {
        StringBuilder line = new StringBuilder(indent);
        for (String word : text.split("\\s+")) {
            if (line.length() > indent.length() && line.length() + 1 + word.length() > WIDTH) {
                sb.append(line).append('\n');
                line = new StringBuilder(indent);
            }
            if (line.length() > indent.length()) {
                line.append(' ');
            }
            line.append(word);
        }
        sb.append(line).append('\n');
    }
}
