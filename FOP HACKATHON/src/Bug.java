public abstract class Bug {
    public static final int MIN_EXPLANATION_LENGTH = 10;

    protected String[] codeLines;
    protected int lineCount;
    protected int bugLine; // 1-based
    protected String scenario;
    protected String sotongIntro;
    protected String[] keywords;
    protected int keywordCount;

    public Bug(String scenario, String sotongIntro, String[] codeLines,
               int bugLine, String[] keywords) {
        this.scenario = scenario;
        this.sotongIntro = sotongIntro;
        this.codeLines = codeLines;
        this.lineCount = codeLines.length;   // derived, so it can never disagree with the array
        this.bugLine = bugLine;
        this.keywords = keywords;
        this.keywordCount = keywords.length;
    }

    public String[] getCodeLines() { return codeLines; }
    public int getLineCount() { return lineCount; }
    public int getBugLine() { return bugLine; }
    public String getScenario() { return scenario; }
    public String getSotongIntro() { return sotongIntro; }
    public String[] getKeywords() { return keywords; }
    public int getKeywordCount() { return keywordCount; }

    public abstract String getCategory();
    public abstract String getFollowUp();
    public abstract boolean checkExplanation(String text) throws EmptyExplanationException;

    // Checked exceptions so the GUI can show a clear message for bad input.
    public boolean checkLine(int chosenLine) throws InvalidLineException {
        if (chosenLine < 1) {
            throw new InvalidLineException();
        }
        if (chosenLine > lineCount) {
            throw new InvalidLineException(chosenLine, lineCount);
        }
        return chosenLine == bugLine;
    }

    // Every subclass calls this first, so blank/short text is rejected the same way everywhere.
    protected void validateExplanation(String text) throws EmptyExplanationException {
        if (text == null || text.trim().length() < MIN_EXPLANATION_LENGTH) {
            throw new EmptyExplanationException();
        }
    }

    // Each keyword counts at most once, however many times it appears.
    protected int countKeywordMatches(String text) {
        String lower = text.toLowerCase();
        int matches = 0;
        for (int i = 0; i < keywordCount; i++) {
            if (lower.contains(keywords[i].toLowerCase())) {
                matches++;
            }
        }
        return matches;
    }

    // Cheap safety net for AI-generated questions: does the marked line at least look
    // like this kind of bug? Subclasses override it. All stored questions pass it too.
    public boolean bugLineLooksRight() {
        return true;
    }

    // The text of the buggy line, or "" if bugLine is out of range.
    protected String bugLineText() {
        if (bugLine < 1 || bugLine > lineCount) {
            return "";
        }
        return codeLines[bugLine - 1];
    }
}
