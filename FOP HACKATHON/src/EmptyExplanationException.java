public class EmptyExplanationException extends Exception {
    public EmptyExplanationException() {
        super("Your explanation is too short. Tell Sotong why the line is wrong and how to fix it (at least 10 characters).");
    }
}
