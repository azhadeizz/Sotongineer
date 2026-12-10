public class InvalidLineException extends Exception {
    public InvalidLineException() {
        super("Please click a line of code first before submitting.");
    }
    public InvalidLineException(int chosen, int lineCount) {
        super("Line " + chosen + " is outside the code. Pick a line between 1 and " + lineCount + ".");
    }
}
