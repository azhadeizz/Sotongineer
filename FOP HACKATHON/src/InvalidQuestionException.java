/**
 * InvalidQuestionException
 * Thrown when someone tries to add a snippet that cannot be saved:
 * an unknown category, an empty field, a bug line outside the code,
 * or text containing the file separators | or ~~.
 *
 * Owner: Member 2 (Data Layer)
 */
public class InvalidQuestionException extends Exception {

    public InvalidQuestionException(String message) {
        super(message);
    }
}
