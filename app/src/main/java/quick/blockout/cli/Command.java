package quick.blockout.cli;

import java.io.IOException;
import java.io.PrintStream;
import java.util.List;

/**
 * One subcommand of the command line, such as {@code explain} or {@code build}.
 * {@link Cli} picks the command by its name and handles the errors it throws.
 */
public interface Command {

    /** The word that selects this command. */
    String name();

    /**
     * Positional arguments after the name, for the help text, such as {@code "[out-dir]"}.
     * Options come from {@link #options()}.
     */
    String arguments();

    /**
     * The {@code --options} this command accepts. Help text and argument parsing
     * ({@link Arguments#parse}) both read this list; none by default.
     */
    default List<Option> options() {
        return List.of();
    }

    /** One line on what the command does. */
    String summary();

    /**
     * Runs the command with the arguments after its name, writing results to {@code out}.
     *
     * @throws UsageException  if the arguments are wrong
     * @throws InputException  if the model file describes an invalid model
     * @throws IOException     if a file cannot be read or written
     */
    void run(List<String> args, PrintStream out) throws IOException;
}
