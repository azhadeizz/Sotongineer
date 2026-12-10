public class TypeMismatchBug extends Bug {
    public TypeMismatchBug(String scenario, String sotongIntro, String[] codeLines,
                int bugLine, String[] keywords) {
        super(scenario, sotongIntro, codeLines, bugLine, keywords);
    }

    public String getCategory() {
        return "TYPE";
    }

    public String getFollowUp() {
        return "But if both numbers are ints, what does Java do with the decimal part before it is stored?";
    }

    public boolean checkExplanation(String text) throws EmptyExplanationException {
        validateExplanation(text);
        // Needs 2 keyword hits AND one of the type-fix words.
        String lower = text.toLowerCase();
        boolean mentionsFix = lower.contains("cast") || lower.contains("double") || lower.contains("decimal");
        return countKeywordMatches(text) >= 2 && mentionsFix;
    }

    // The buggy line should divide, or cast to int.
    public boolean bugLineLooksRight() {
        String line = bugLineText();
        return line.contains("/") || line.contains("(int)");
    }
}
