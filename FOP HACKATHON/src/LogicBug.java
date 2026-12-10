public class LogicBug extends Bug {
    public LogicBug(String scenario, String sotongIntro, String[] codeLines,
                int bugLine, String[] keywords) {
        super(scenario, sotongIntro, codeLines, bugLine, keywords);
    }

    public String getCategory() {
        return "LOGIC";
    }

    public String getFollowUp() {
        return "Okay, but what exactly happens on the very last loop or comparison when the value is at the edge?";
    }

    public boolean checkExplanation(String text) throws EmptyExplanationException {
        validateExplanation(text);
        // Logic bugs are described in many ways, so 2 keyword hits is enough.
        return countKeywordMatches(text) >= 2;
    }

    // The buggy line should contain a comparison or a logical operator.
    public boolean bugLineLooksRight() {
        String line = bugLineText();
        return line.contains("<") || line.contains(">") || line.contains("&&")
                || line.contains("||") || line.contains("==") || line.contains("!=");
    }
}
