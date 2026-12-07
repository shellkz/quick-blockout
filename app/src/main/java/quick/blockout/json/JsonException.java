package quick.blockout.json;

/** The text is not valid JSON; the message gives the line and column. */
public class JsonException extends RuntimeException {

    public JsonException(String message) {
        super(message);
    }
}
