// Member 1 - AI question generator.
//
// This class never touches the network (AIHelper does that). It only:
//   1) builds the prompt text,
//   2) checks the AI reply very carefully, because the AI can be wrong, and
//   3) turns a Bug back into one data-file line so the question can be saved.
//
// The AI marks the buggy line with //<<BUG. We never trust a line NUMBER from the AI,
// because language models often miscount; we find the marker and count the line ourselves.
public class QuestionGenerator {
    public static final String MARKER = "<<BUG";   // the AI writes  //<<BUG  at the end of the buggy line
    public static final int MIN_LINES = 5;
    public static final int MAX_LINES = 14;
    public static final int MAX_KEYWORDS = 14;

    // Comment words that would give the answer away to the student.
    private static final String[] GIVEAWAYS = {"bug", "error", "wrong", "fix", "mistake", "incorrect", "problem"};

    // ---------- 1) the prompt ----------

    // category is STRING, TYPE or LOGIC (the same codes as questions.txt).
    // usedScenarios[0..usedCount-1] are scenario names already in the bank, so the AI does not repeat them.
    public static String buildPrompt(String category, String[] usedScenarios, int usedCount)
            throws InvalidGeneratedQuestionException {
        String kind = describe(category);
        String avoid = "none";
        if (usedCount > 0) {
            avoid = "";
            for (int i = 0; i < usedCount; i++) {
                if (i > 0) {
                    avoid = avoid + ", ";
                }
                avoid = avoid + usedScenarios[i];
            }
        }
        return "You write debugging exercises for first-year Java students at a Malaysian university.\n"
             + "Write ONE short Java program that has EXACTLY ONE bug of this kind: " + kind + ".\n\n"
             + "Rules:\n"
             + "- 6 to 12 lines. One public class with a main method. Basic Java only (variables, if, for, arrays, String).\n"
             + "- The program must compile. The bug compiles too; it just gives a wrong result.\n"
             + "- The scenario must come from Malaysian student life (CGPA, attendance, nasi lemak, matric number, hostel fee, library, bus fare).\n"
             + "- Do NOT reuse these scenarios: " + avoid + ".\n"
             + "- Write //" + MARKER + " at the end of the one buggy line. Write no other comment that hints at the bug.\n"
             + "- Never use the characters | or ~ anywhere.\n\n"
             + "Reply in exactly this format and write nothing else:\n"
             + "SCENARIO: <2 to 4 words>\n"
             + "INTRO: Senior, <one cheerful sentence where Sotong says his program works>\n"
             + "KEYWORDS: <5 to 8 lowercase words a student might use to explain the bug, separated by ;>\n"
             + "CODE:\n"
             + "<the program, one statement per line>\n"
             + "END";
    }

    // ---------- 2) check the reply ----------

    // Returns a ready-to-play Bug, or throws InvalidGeneratedQuestionException with the reason.
    public static Bug parseReply(String reply, String category, String[] usedScenarios, int usedCount)
            throws InvalidGeneratedQuestionException {
        describe(category);   // rejects an unknown category
        if (reply == null || reply.trim().length() == 0) {
            throw new InvalidGeneratedQuestionException("the reply was empty.");
        }

        String text = reply;
        // If AIHelper left the JSON escapes in, the whole reply is ONE line with a literal backslash-n.
        if (text.indexOf('\n') < 0 && text.indexOf("\\n") >= 0) {
            text = text.replace("\\n", "\n").replace("\\\"", "\"").replace("\\t", "    ");
        }
        String[] raw = text.replace("\r", "").split("\n");

        String scenario = "";
        String intro = "";
        String keywordText = "";
        String[] code = new String[MAX_LINES];
        int codeCount = 0;
        boolean inCode = false;

        for (int i = 0; i < raw.length; i++) {
            String line = raw[i].replace("\t", "    ");
            String trimmed = line.trim();
            if (trimmed.startsWith("```")) {
                continue;                                   // markdown fence, not part of the answer
            }
            if (inCode) {
                if (trimmed.equalsIgnoreCase("END")) {
                    break;
                }
                if (trimmed.length() == 0) {
                    continue;                               // blank lines would shift the line numbers
                }
                if (codeCount == MAX_LINES) {
                    throw new InvalidGeneratedQuestionException("the program is longer than " + MAX_LINES + " lines.");
                }
                code[codeCount] = stripRight(line);
                codeCount++;
            } else {
                String label = trimmed.replace("*", "");    // the AI sometimes writes **SCENARIO:**
                String upper = label.toUpperCase();
                if (upper.startsWith("SCENARIO:")) {
                    scenario = label.substring(9).trim();
                } else if (upper.startsWith("INTRO:")) {
                    intro = label.substring(6).trim();
                } else if (upper.startsWith("KEYWORDS:")) {
                    keywordText = label.substring(9).trim();
                } else if (upper.startsWith("CODE:")) {
                    inCode = true;
                }
            }
        }

        if (!inCode) {
            throw new InvalidGeneratedQuestionException("there is no CODE: section.");
        }
        if (scenario.length() < 2 || scenario.length() > 40) {
            throw new InvalidGeneratedQuestionException("the SCENARIO name is missing or too long.");
        }
        for (int i = 0; i < usedCount; i++) {
            if (usedScenarios[i].equalsIgnoreCase(scenario)) {
                throw new InvalidGeneratedQuestionException("the scenario \"" + scenario + "\" was already used.");
            }
        }
        if (codeCount < MIN_LINES) {
            throw new InvalidGeneratedQuestionException("the program has only " + codeCount + " lines.");
        }

        // Find the marker, remember its line, and remove it from the text the student will see.
        int bugLine = 0;
        int markers = 0;
        for (int i = 0; i < codeCount; i++) {
            int at = code[i].indexOf(MARKER);
            if (at >= 0) {
                markers++;
                bugLine = i + 1;
                int cut = at;
                while (cut > 0 && (code[i].charAt(cut - 1) == ' ' || code[i].charAt(cut - 1) == '/'
                        || code[i].charAt(cut - 1) == '*')) {
                    cut--;                                  // also remove the // or /* in front of the marker
                }
                code[i] = code[i].substring(0, cut);
            }
        }
        if (markers != 1) {
            throw new InvalidGeneratedQuestionException("expected exactly one //" + MARKER
                    + " marker but found " + markers + ".");
        }
        if (code[bugLine - 1].trim().length() == 0) {
            throw new InvalidGeneratedQuestionException("the marker is on a line with no code.");
        }

        // The data file uses | and ~~ as separators, so they must not appear in any text.
        if (hasDelimiter(scenario) || hasDelimiter(intro)) {
            throw new InvalidGeneratedQuestionException("the scenario or intro contains | or ~~.");
        }
        for (int i = 0; i < codeCount; i++) {
            if (hasDelimiter(code[i])) {
                throw new InvalidGeneratedQuestionException("line " + (i + 1)
                        + " contains | or ~~, which the data file uses as separators.");
            }
            if (hasGiveawayComment(code[i])) {
                throw new InvalidGeneratedQuestionException("line " + (i + 1)
                        + " has a comment that gives the answer away.");
            }
        }
        if (intro.length() == 0 || intro.length() > 140) {
            intro = "Senior, my " + scenario.toLowerCase() + " works perfectly!";
        }

        // Keywords: the category's required words FIRST (so checkExplanation can always succeed),
        // then the AI's extra words, no duplicates, at most MAX_KEYWORDS.
        String[] keywords = new String[MAX_KEYWORDS];
        int keywordCount = 0;
        String[] defaults = defaultKeywords(category);
        for (int i = 0; i < defaults.length; i++) {
            keywordCount = addKeyword(keywords, keywordCount, defaults[i]);
        }
        String[] fromAi = keywordText.split("[;,]");
        for (int i = 0; i < fromAi.length; i++) {
            keywordCount = addKeyword(keywords, keywordCount, fromAi[i]);
        }
        String[] finalKeywords = new String[keywordCount];
        for (int i = 0; i < keywordCount; i++) {
            finalKeywords[i] = keywords[i];
        }

        String[] lines = new String[codeCount];
        for (int i = 0; i < codeCount; i++) {
            lines[i] = code[i];
        }

        Bug bug = make(category, scenario, intro, lines, bugLine, finalKeywords);
        // Last safety net: does the marked line look like this kind of bug at all?
        if (!bug.bugLineLooksRight()) {
            throw new InvalidGeneratedQuestionException("line " + bugLine + " does not look like a "
                    + category + " bug.");
        }
        return bug;
    }

    // ---------- 3) save ----------

    // One line in the same 6-field format as questions.txt:
    // CATEGORY|Scenario|bugLine|intro|code line~~code line~~...|keyword;keyword;...
    public static String toFileLine(Bug b) {
        StringBuilder sb = new StringBuilder();
        sb.append(b.getCategory()).append('|');
        sb.append(b.getScenario()).append('|');
        sb.append(b.getBugLine()).append('|');
        sb.append(b.getSotongIntro()).append('|');
        String[] lines = b.getCodeLines();
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) {
                sb.append("~~");
            }
            sb.append(lines[i]);
        }
        sb.append('|');
        String[] kw = b.getKeywords();
        for (int i = 0; i < kw.length; i++) {
            if (i > 0) {
                sb.append(';');
            }
            sb.append(kw[i]);
        }
        return sb.toString();
    }

    // ---------- helpers ----------

    private static String describe(String category) throws InvalidGeneratedQuestionException {
        if ("STRING".equals(category)) {
            return "comparing Strings with == (or !=) instead of equals()";
        }
        if ("TYPE".equals(category)) {
            return "integer division, or an (int) cast, that wrongly throws away the decimal part";
        }
        if ("LOGIC".equals(category)) {
            return "a logic slip such as an off-by-one loop start or end, a comparison at the boundary that uses > "
                 + "instead of >= (or the reverse), or && used where the condition can never be true";
        }
        throw new InvalidGeneratedQuestionException("unknown bug type \"" + category + "\".");
    }

    // These must include the words that each subclass's checkExplanation demands
    // (equals for STRING; cast, double or decimal for TYPE), otherwise nobody could ever answer.
    private static String[] defaultKeywords(String category) {
        if (category.equals("STRING")) {
            return new String[]{"equals", "compare", "reference", "string", "object", "=="};
        }
        if (category.equals("TYPE")) {
            return new String[]{"int", "integer", "double", "cast", "division", "decimal", "truncate"};
        }
        return new String[]{"loop", "boundary", "condition", "operator", "index", "off-by-one", "edge"};
    }

    // Adds one keyword to list[0..count-1] and returns the new count (the array + counter pattern).
    private static int addKeyword(String[] list, int count, String word) {
        String w = word.trim().toLowerCase();
        w = w.replace("`", "").replace("\"", "").replace("'", "");
        if (w.length() < 1 || w.length() > 20 || w.indexOf('|') >= 0 || w.indexOf('~') >= 0) {
            return count;
        }
        if (count == list.length) {
            return count;
        }
        for (int i = 0; i < count; i++) {
            if (list[i].equals(w)) {
                return count;
            }
        }
        list[count] = w;
        return count + 1;
    }

    private static Bug make(String category, String scenario, String intro, String[] lines,
                            int bugLine, String[] keywords) {
        if (category.equals("STRING")) {
            return new StringComparisonBug(scenario, intro, lines, bugLine, keywords);
        }
        if (category.equals("TYPE")) {
            return new TypeMismatchBug(scenario, intro, lines, bugLine, keywords);
        }
        return new LogicBug(scenario, intro, lines, bugLine, keywords);
    }

    private static boolean hasDelimiter(String s) {
        return s.indexOf('|') >= 0 || s.indexOf("~~") >= 0;
    }

    private static boolean hasGiveawayComment(String line) {
        int start = line.indexOf("//");
        int block = line.indexOf("/*");
        if (start < 0 || (block >= 0 && block < start)) {
            start = block;
        }
        if (start < 0) {
            return false;
        }
        String comment = line.substring(start).toLowerCase();
        for (int i = 0; i < GIVEAWAYS.length; i++) {
            if (comment.contains(GIVEAWAYS[i])) {
                return true;
            }
        }
        return false;
    }

    private static String stripRight(String s) {
        int end = s.length();
        while (end > 0 && s.charAt(end - 1) == ' ') {
            end--;
        }
        return s.substring(0, end);
    }
}
