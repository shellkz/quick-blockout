package quick.blockout.cli;

import java.io.IOException;
import java.io.PrintStream;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import quick.blockout.json.JsonException;

/**
 * The command line: picks a {@link Command} by its first argument and turns its errors
 * into a message on stderr and an exit code.
 *
 * <p>Exit codes: {@value #OK} success, {@value #FAILED} invalid model or failed I/O,
 * {@value #USAGE} wrong command line.
 */
public final class Cli {

    public static final String PROGRAM = "quick-blockout";

    public static final int OK = 0;
    public static final int FAILED = 1;
    public static final int USAGE = 2;

    private final Map<String, Command> commands = new LinkedHashMap<>();

    public Cli(List<Command> commands) {
        for (Command command : commands) {
            this.commands.put(command.name(), command);
        }
    }

    /** Runs the command named by {@code args[0]}; returns the exit code. */
    public int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length == 0 || args[0].equals("help") || args[0].equals("--help")
                || args[0].equals("-h")) {
            (args.length == 0 ? err : out).print(usage());
            return args.length == 0 ? USAGE : OK;
        }
        Command command = commands.get(args[0]);
        if (command == null) {
            err.println("error: unknown command \"" + args[0] + "\"");
            err.print(usage());
            return USAGE;
        }
        try {
            command.run(Arrays.asList(args).subList(1, args.length), out);
            return OK;
        } catch (UsageException e) {
            err.println("error: " + e.getMessage());
            err.println(("usage: " + PROGRAM + " " + command.name() + " " + command.arguments()).strip());
            return USAGE;
        } catch (JsonException | InputException e) {
            err.println("error: " + e.getMessage());
            return FAILED;
        } catch (IOException e) {
            err.println("error: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            return FAILED;
        } catch (RuntimeException e) {
            // Something the checks above did not catch, such as a CSG failure.
            err.println("error: " + e);
            return FAILED;
        }
    }

    private String usage() {
        StringBuilder sb = new StringBuilder("usage:\n");
        for (Command command : commands.values()) {
            String line = "  " + PROGRAM + " " + command.name() + " " + command.arguments();
            sb.append(String.format("%-58s %s%n", line, command.summary()));
        }
        sb.append("Run \"").append(PROGRAM).append(" explain\" for the model format and examples.\n");
        return sb.toString();
    }
}
