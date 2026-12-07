package quick.blockout.cli;

/**
 * The model file is valid JSON but does not describe a valid model. The message starts
 * with the JSON path of the problem, such as {@code solid.union[2].cylinder.radius}.
 */
public class InputException extends RuntimeException {

    public InputException(String path, String message) {
        super(path + ": " + message);
    }
}
