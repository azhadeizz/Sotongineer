public class StringComparisonBug extends Bug {
    public StringComparisonBug(String scenario, String sotongIntro, String[] codeLines,
                int bugLine, String[] keywords) {
        super(scenario, sotongIntro, codeLines, bugLine, keywords);
    }

    public String getCategory() {
        return "STRING";
    }

    public String getFollowUp() {
        return "So what would happen if two Strings hold the same text but are different objects?";
    }

    public boolean checkExplanation(String text) throws EmptyExplanationException {
        validateExplanation(text);
        // Must mention equals AND at least one other idea (reference, compare, ...).
        String lower = text.toLowerCase();
        return lower.contains("equals") && countKeywordMatches(text) >= 2;
    }

    // The buggy line should compare with == or != and must not already use equals.
    public boolean bugLineLooksRight() {
        String line = bugLineText();
        return (line.contains("==") || line.contains("!=")) && !line.contains(".equals");
    }
}
