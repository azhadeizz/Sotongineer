// Thrown when the AI's reply cannot be turned into a safe, playable question.
// The caller catches it and uses a stored question instead, so the game never stops.
public class InvalidGeneratedQuestionException extends Exception {
    public InvalidGeneratedQuestionException(String reason) {
        super("AI question rejected: " + reason);
    }
}
