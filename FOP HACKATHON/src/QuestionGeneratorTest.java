import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;

// Tests for QuestionGenerator. No internet needed: the "AI replies" below are typed in by hand,
// including bad ones, so we can prove every bad reply is rejected and every good one is accepted.
// Run from the member1 folder (it also reads data/questions.txt).
public class QuestionGeneratorTest {
    static int passed = 0;
    static int failed = 0;

    static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS: " + name);
        } else {
            failed++;
            System.out.println("FAIL: " + name);
        }
    }

    // Joins lines with \n, like a plain-text AI reply.
    static String join(String[] lines) {
        String s = "";
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) {
                s = s + "\n";
            }
            s = s + lines[i];
        }
        return s;
    }

    // Returns the Bug, or null if the reply was rejected.
    static Bug tryParse(String reply, String category, String[] used, int usedCount) {
        try {
            return QuestionGenerator.parseReply(reply, category, used, usedCount);
        } catch (InvalidGeneratedQuestionException e) {
            return null;
        }
    }

    // Returns the rejection message, or "ACCEPTED" if the reply was not rejected.
    static String rejection(String reply, String category, String[] used, int usedCount) {
        try {
            QuestionGenerator.parseReply(reply, category, used, usedCount);
            return "ACCEPTED";
        } catch (InvalidGeneratedQuestionException e) {
            return e.getMessage();
        }
    }

    static boolean hasKeyword(Bug b, String word) {
        String[] kw = b.getKeywords();
        for (int i = 0; i < kw.length; i++) {
            if (kw[i].equals(word)) {
                return true;
            }
        }
        return false;
    }

    static final String[] STRING_REPLY = {
        "SCENARIO: Hostel Key Check",
        "INTRO: Senior, my hostel key checker never lets the wrong person in!",
        "KEYWORDS: equals;compare;string;reference;==",
        "CODE:",
        "public class KeyCheck {",
        "    public static void main(String[] args) {",
        "        String saved = \"K1234\";",
        "        String typed = new String(\"K1234\");",
        "        if (saved == typed) {   //<<BUG",
        "            System.out.println(\"Door opens\");",
        "        } else {",
        "            System.out.println(\"Door stays locked\");",
        "        }",
        "    }",
        "}",
        "END"
    };

    static final String[] TYPE_REPLY = {
        "SCENARIO: Bus Fare Split",
        "INTRO: Senior, my bus fare splitter is super accurate!",
        "KEYWORDS: int;division;decimal;double;cast",
        "CODE:",
        "public class FareSplit {",
        "    public static void main(String[] args) {",
        "        int totalFare = 25;",
        "        int friends = 4;",
        "        double each = totalFare / friends;   //<<BUG",
        "        System.out.println(\"Each pays RM\" + each);",
        "    }",
        "}",
        "END"
    };

    static final String[] LOGIC_REPLY = {
        "SCENARIO: Class Mark Total",
        "INTRO: Senior, my total goes through all the marks, easy!",
        "KEYWORDS: loop;index;length;boundary;off-by-one",
        "CODE:",
        "public class MarkTotal {",
        "    public static void main(String[] args) {",
        "        int[] marks = {60, 75, 80};",
        "        int total = 0;",
        "        for (int i = 0; i <= marks.length; i++) {   //<<BUG",
        "            total = total + marks[i];",
        "        }",
        "        System.out.println(\"Total: \" + total);",
        "    }",
        "}",
        "END"
    };

    public static void main(String[] args) {
        String[] none = new String[0];
        String stringReply = join(STRING_REPLY);
        String typeReply = join(TYPE_REPLY);
        String logicReply = join(LOGIC_REPLY);

        // ----- good replies -----
        System.out.println("--- good replies are accepted ---");
        Bug s = tryParse(stringReply, "STRING", none, 0);
        Bug t = tryParse(typeReply, "TYPE", none, 0);
        Bug l = tryParse(logicReply, "LOGIC", none, 0);
        check("STRING reply accepted", s != null);
        check("TYPE reply accepted", t != null);
        check("LOGIC reply accepted", l != null);
        if (s == null || t == null || l == null) {
            System.out.println("Cannot go on without the three good replies.");
            System.out.println("Passed: " + passed + "  Failed: " + failed);
            return;
        }
        check("STRING: right subclass and category", s instanceof StringComparisonBug && s.getCategory().equals("STRING"));
        check("TYPE: right subclass and category", t instanceof TypeMismatchBug && t.getCategory().equals("TYPE"));
        check("LOGIC: right subclass and category", l instanceof LogicBug && l.getCategory().equals("LOGIC"));
        check("STRING: 11 code lines", s.getLineCount() == 11);
        check("STRING: bugLine found from the marker = 5", s.getBugLine() == 5);
        check("TYPE: bugLine = 5", t.getBugLine() == 5);
        check("LOGIC: bugLine = 5", l.getBugLine() == 5);
        check("marker and trailing spaces removed from the buggy line",
                s.getCodeLines()[4].equals("        if (saved == typed) {"));
        check("intro kept", s.getSotongIntro().equals("Senior, my hostel key checker never lets the wrong person in!"));
        try {
            check("checkLine(5) is true", s.checkLine(5));
            check("checkLine(3) is false", !s.checkLine(3));
        } catch (InvalidLineException e) {
            check("checkLine on a generated question should not throw", false);
        }
        try {
            check("STRING generated question can be answered",
                    s.checkExplanation("== compares references, so use equals() to compare the string text"));
            check("TYPE generated question can be answered",
                    t.checkExplanation("int division drops the decimal, so cast one side to double"));
            check("LOGIC generated question can be answered",
                    l.checkExplanation("the loop uses <= so the index goes past the array length"));
        } catch (EmptyExplanationException e) {
            check("good explanations should not be 'empty'", false);
        }

        // ----- keywords -----
        System.out.println("--- keywords ---");
        check("STRING keywords always include equals", hasKeyword(s, "equals"));
        check("TYPE keywords include cast, double and decimal",
                hasKeyword(t, "cast") && hasKeyword(t, "double") && hasKeyword(t, "decimal"));
        check("AI's extra keyword is kept (LOGIC: length)", hasKeyword(l, "length"));
        boolean noDuplicates = true;
        String[] kw = s.getKeywords();
        for (int i = 0; i < kw.length; i++) {
            for (int j = i + 1; j < kw.length; j++) {
                if (kw[i].equals(kw[j])) {
                    noDuplicates = false;
                }
            }
        }
        check("no duplicate keywords", noDuplicates);
        check("at most MAX_KEYWORDS keywords", s.getKeywordCount() <= QuestionGenerator.MAX_KEYWORDS);
        String noKeywordLine = stringReply.replace("KEYWORDS: equals;compare;string;reference;==\n", "");
        Bug noKw = tryParse(noKeywordLine, "STRING", none, 0);
        check("reply with no KEYWORDS line still works and still has equals", noKw != null && hasKeyword(noKw, "equals"));
        try {
            check("...and can still be answered",
                    noKw != null && noKw.checkExplanation("use equals instead of ==, it will compare the string"));
        } catch (EmptyExplanationException e) {
            check("...and can still be answered", false);
        }

        // ----- messy but fixable replies -----
        System.out.println("--- messy but fixable replies ---");
        check("code wrapped in ``` fences with chatter around it",
                tryParse("Sure! Here is your exercise:\n```\n" + stringReply + "\n```\nHope it helps!", "STRING", none, 0) != null);
        check("Windows line endings (\\r\\n)", tryParse(stringReply.replace("\n", "\r\n"), "STRING", none, 0) != null);
        String undecoded = stringReply.replace("\"", "\\\"").replace("\n", "\\n");
        Bug fromJson = tryParse(undecoded, "STRING", none, 0);
        check("JSON escapes left in (literal backslash-n and \\\")", fromJson != null && fromJson.getBugLine() == 5);
        check("missing END line", tryParse(stringReply.replace("\nEND", ""), "STRING", none, 0) != null);
        check("bold labels like **SCENARIO:**",
                tryParse(stringReply.replace("SCENARIO:", "**SCENARIO:**"), "STRING", none, 0) != null);
        check("marker written as '// <<BUG'", tryParse(stringReply.replace("//<<BUG", "// <<BUG"), "STRING", none, 0) != null);
        check("blank lines inside the code do not shift the bug line",
                tryParse(stringReply.replace("    public static void main", "\n    public static void main"), "STRING", none, 0).getBugLine() == 5);
        check("missing INTRO gets a default",
                tryParse(stringReply.replace("INTRO: Senior, my hostel key checker never lets the wrong person in!\n", ""), "STRING", none, 0)
                        .getSotongIntro().equals("Senior, my hostel key check works perfectly!"));

        // ----- bad replies are rejected -----
        System.out.println("--- bad replies are rejected ---");
        check("null reply", !rejection(null, "STRING", none, 0).equals("ACCEPTED"));
        check("empty reply", !rejection("   ", "STRING", none, 0).equals("ACCEPTED"));
        check("no CODE section", rejection("SCENARIO: Hostel Key Check\nINTRO: hi", "STRING", none, 0).contains("CODE"));
        check("no marker", rejection(stringReply.replace("   //<<BUG", ""), "STRING", none, 0).contains("found 0"));
        check("two markers", rejection(stringReply.replace("System.out.println(\"Door opens\");",
                "System.out.println(\"Door opens\"); //<<BUG"), "STRING", none, 0).contains("found 2"));
        check("marker alone on its own line", !rejection(stringReply.replace("        if (saved == typed) {   //<<BUG",
                "        if (saved == typed) {\n//<<BUG"), "STRING", none, 0).equals("ACCEPTED"));
        check("| in the code (would break the data file)",
                rejection(stringReply.replace("\"Door opens\"", "\"Open | Door\""), "STRING", none, 0).contains("separators"));
        check("~~ in the code (would break the data file)",
                rejection(stringReply.replace("\"Door opens\"", "\"Open ~~ Door\""), "STRING", none, 0).contains("separators"));
        check("comment that gives the answer away",
                rejection(stringReply.replace("String saved = \"K1234\";", "String saved = \"K1234\"; // the bug is below"),
                        "STRING", none, 0).contains("gives the answer away"));
        check("harmless comment is allowed",
                tryParse(stringReply.replace("String saved = \"K1234\";", "String saved = \"K1234\"; // saved key"),
                        "STRING", none, 0) != null);
        check("scenario already used (ignores upper/lower case)",
                rejection(stringReply, "STRING", new String[]{"matric check", "hostel KEY check"}, 2).contains("already used"));
        check("too short (3 lines)", rejection("SCENARIO: Tiny One\nCODE:\na //<<BUG\nb\nc\nEND", "STRING", none, 0).contains("only 3 lines"));
        String tooLong = "SCENARIO: Long One\nCODE:\nint a = 1; //<<BUG\nint b;\nint c;\nint d;\nint e;\nint f;\nint g;\nint h;"
                + "\nint i;\nint j;\nint k;\nint m;\nint n;\nint o;\nint p;\nEND";
        check("too long (15 lines)", rejection(tooLong, "STRING", none, 0).contains("longer than"));
        check("unknown bug type", rejection(stringReply, "XYZ", none, 0).contains("unknown bug type"));
        check("STRING question whose bug line has no ==",
                rejection(stringReply.replace("saved == typed", "saved.equals(typed)"), "STRING", none, 0).contains("does not look like"));
        check("TYPE question whose bug line has no division or (int)",
                rejection(typeReply.replace("totalFare / friends", "totalFare + friends"), "TYPE", none, 0).contains("does not look like"));
        check("LOGIC question whose bug line has no comparison",
                rejection(logicReply.replace("i <= marks.length", "i++"), "LOGIC", none, 0).contains("does not look like"));

        // ----- prompt -----
        System.out.println("--- prompt ---");
        try {
            String prompt = QuestionGenerator.buildPrompt("STRING", new String[]{"Matric Check", "CGPA Calculator"}, 2);
            check("prompt asks for EXACTLY ONE bug", prompt.contains("EXACTLY ONE"));
            check("prompt lists the scenarios to avoid", prompt.contains("Matric Check, CGPA Calculator"));
            check("prompt asks for the //<<BUG marker", prompt.contains("//<<BUG"));
            check("prompt names the bug kind (equals)", prompt.contains("equals()"));
            check("prompt forbids | and ~", prompt.contains("Never use the characters | or ~"));
            check("prompt with no used scenarios says none", QuestionGenerator.buildPrompt("TYPE", none, 0).contains("reuse these scenarios: none."));
        } catch (InvalidGeneratedQuestionException e) {
            check("buildPrompt should not throw for a known type", false);
        }
        try {
            QuestionGenerator.buildPrompt("XYZ", none, 0);
            check("buildPrompt rejects an unknown type", false);
        } catch (InvalidGeneratedQuestionException e) {
            check("buildPrompt rejects an unknown type", true);
        }

        // ----- save and reload round trip -----
        System.out.println("--- save and reload ---");
        Bug[] three = {s, t, l};
        boolean roundTrip = true;
        boolean sixFields = true;
        for (int i = 0; i < three.length; i++) {
            String fileLine = QuestionGenerator.toFileLine(three[i]);
            String[] parts = fileLine.split("\\|");
            if (parts.length != 6) {
                sixFields = false;
                continue;
            }
            // Rebuild it the way the real file loader does (same split rules as Member1Test).
            Bug back = Member1Test.make(parts[0], parts[1], parts[3], parts[4].split("~~"),
                    Integer.parseInt(parts[2]), parts[5].split(";"));
            if (back == null || !QuestionGenerator.toFileLine(back).equals(fileLine)) {
                roundTrip = false;
            }
        }
        check("saved line has exactly 6 fields (same format as questions.txt)", sixFields);
        check("a saved question reloads to the identical question", roundTrip);

        // ----- the 12 stored questions must pass the new safety check -----
        System.out.println("--- stored questions still fine ---");
        int total = 0;
        int looksRight = 0;
        try (BufferedReader in = new BufferedReader(new FileReader("data/questions.txt"))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.trim().length() == 0 || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split("\\|");
                Bug b = Member1Test.make(parts[0], parts[1], parts[3], parts[4].split("~~"),
                        Integer.parseInt(parts[2]), parts[5].split(";"));
                total++;
                if (b != null && b.bugLineLooksRight()) {
                    looksRight++;
                }
            }
        } catch (IOException e) {
            check("could read data/questions.txt (run from the member1 folder)", false);
        }
        check("12 stored questions read", total == 12);
        check("all 12 stored questions pass bugLineLooksRight()", looksRight == 12);

        System.out.println();
        System.out.println("Passed: " + passed + "  Failed: " + failed);
    }
}
