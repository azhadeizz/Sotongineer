/**
 * SyntaxBug
 * A bug that stops the code compiling, e.g. a missing semicolon or brace.
 * Written in the same style as Member 1's other Bug subclasses (optional 4th category).
 */
public class SyntaxBug extends Bug {
    public SyntaxBug(String scenario, String sotongIntro, String[] codeLines,
                int bugLine, String[] keywords) {
        super(scenario, sotongIntro, codeLines, bugLine, keywords);
    }

    public String getCategory() {
        return "SYNTAX";
    }

    public String getFollowUp() {
        return "So if the compiler stops here, how come the error message points at a different line sometimes?";
    }

    public boolean checkExplanation(String text) throws EmptyExplanationException {
        validateExplanation(text);
        // Syntax bugs are usually one clear fix, so 1 keyword hit is enough.
        return countKeywordMatches(text) >= 1;
    }
}
