/**
 * AIServiceException
 * Thrown by AIHelper when the AI cannot be reached:
 * missing config.txt, missing API key, no internet, or an error reply from the server.
 * The caller catches it, shows a fallback message, and the program keeps running.
 */
public class AIServiceException extends Exception {

    public AIServiceException(String message) {
        super(message);
    }
}
