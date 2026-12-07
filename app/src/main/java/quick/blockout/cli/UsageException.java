package quick.blockout.cli;

/** The command line is wrong: unknown command, or wrong number or kind of arguments. */
public class UsageException extends RuntimeException {

    public UsageException(String message) {
        super(message);
    }
}
