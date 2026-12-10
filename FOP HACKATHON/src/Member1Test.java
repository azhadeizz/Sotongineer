import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;

public class Member1Test {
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

    // Picks the subclass from the category code (the same job Member 2 does when loading the file).
    static Bug make(String category, String scenario, String intro,
                    String[] lines, int bugLine, String[] kw) {
        if (category.equals("STRING")) {
            return new StringComparisonBug(scenario, intro, lines, bugLine, kw);
        }
        if (category.equals("TYPE")) {
            return new TypeMismatchBug(scenario, intro, lines, bugLine, kw);
        }
        if (category.equals("LOGIC")) {
            return new LogicBug(scenario, intro, lines, bugLine, kw);
        }
        return null;
    }

    // Returns "true", "false" or "EMPTY" so a test can tell a wrong answer from a thrown exception.
    static String run(Bug b, String text) {
        try {
            return String.valueOf(b.checkExplanation(text));
        } catch (EmptyExplanationException e) {
            return "EMPTY";
        }
    }

    // Returns the exception message, or "NO EXCEPTION" if checkLine did not throw.
    static String lineMessage(Bug b, int line) {
        try {
            b.checkLine(line);
            return "NO EXCEPTION";
        } catch (InvalidLineException e) {
            return e.getMessage();
        }
    }

    public static void main(String[] args) {
        // ----- real snippets, one per subclass -----
        String[] matricLines = {
            "public class MatricCheck {",
            "    public static void main(String[] args) {",
            "        String input = \"A24CS0001\";",
            "        String stored = new String(\"A24CS0001\");",
            "        if (input == stored) {",
            "            System.out.println(\"Access granted\");",
            "        } else {",
            "            System.out.println(\"Access denied\");",
            "        }",
            "    }",
            "}"
        };
        String[] cgpaLines = {
            "public class CgpaCalc {",
            "    public static void main(String[] args) {",
            "        int totalPoints = 37;",
            "        int totalCredits = 10;",
            "        double cgpa = totalPoints / totalCredits;",
            "        System.out.println(\"Your CGPA: \" + cgpa);",
            "    }",
            "}"
        };
        String[] quizLines = {
            "public class QuizAverage {",
            "    public static void main(String[] args) {",
            "        int[] scores = {80, 90, 70};",
            "        int sum = 0;",
            "        for (int i = 0; i <= scores.length; i++) {",
            "            sum = sum + scores[i];",
            "        }",
            "        System.out.println(\"Average: \" + sum / 3.0);",
            "    }",
            "}"
        };
        Bug str = make("STRING", "Matric Check", "intro", matricLines, 5,
                new String[]{"equals", "compare", "reference", "string", "object", "=="});
        Bug typ = make("TYPE", "CGPA Calculator", "intro", cgpaLines, 5,
                new String[]{"int", "integer", "double", "cast", "division", "decimal", "truncate"});
        Bug log = make("LOGIC", "Quiz Average", "intro", quizLines, 5,
                new String[]{"loop", "<=", "<", "boundary", "index", "off-by-one", "length"});

        // ----- exceptions -----
        System.out.println("--- Exceptions ---");
        check("InvalidLineException() message",
                new InvalidLineException().getMessage().equals("Please click a line of code first before submitting."));
        String m = new InvalidLineException(12, 8).getMessage();
        check("InvalidLineException(12, 8) mentions 12 and 8", m.contains("12") && m.contains("8"));
        check("InvalidLineException(12, 8) exact message",
                m.equals("Line 12 is outside the code. Pick a line between 1 and 8."));
        check("EmptyExplanationException message",
                new EmptyExplanationException().getMessage().equals(
                "Your explanation is too short. Tell Sotong why the line is wrong and how to fix it (at least 10 characters)."));
        // Member 2 now supplies the text for these two, so we only check the message is passed through.
        check("QuestionBankEmptyException passes message through",
                new QuestionBankEmptyException("Question bank is empty").getMessage().equals("Question bank is empty"));
        check("CorruptDataFileException passes message through",
                new CorruptDataFileException("Cannot read questions.txt: line 4 is corrupted (missing field).")
                        .getMessage().equals("Cannot read questions.txt: line 4 is corrupted (missing field)."));

        // ----- checkLine -----
        System.out.println("--- Bug.checkLine ---");
        try {
            check("checkLine correct line -> true", str.checkLine(5) == true);
            check("checkLine wrong valid line -> false", str.checkLine(3) == false);
        } catch (InvalidLineException e) {
            check("checkLine valid lines should not throw", false);
        }
        String noLine = "Please click a line of code first before submitting.";
        check("checkLine(0) -> no-line message", lineMessage(str, 0).equals(noLine));
        check("checkLine(-1) -> no-line message", lineMessage(str, -1).equals(noLine));
        int past = str.getLineCount() + 1;
        check("checkLine(lineCount + 1) -> out-of-range message",
                lineMessage(str, past).equals("Line " + past + " is outside the code. Pick a line between 1 and "
                        + str.getLineCount() + "."));

        // ----- checkExplanation -----
        System.out.println("--- checkExplanation ---");
        Bug[] three = {str, typ, log};
        String[] bad = {null, "", "   ", "short"};
        for (int i = 0; i < three.length; i++) {
            for (int j = 0; j < bad.length; j++) {
                check(three[i].getCategory() + " rejects [" + bad[j] + "]", run(three[i], bad[j]).equals("EMPTY"));
            }
            check(three[i].getCategory() + " vague explanation -> false",
                    run(three[i], "this line is just wrong somehow").equals("false"));
        }
        check("STRING good explanation -> true", run(str, "== compares objects, should use equals()").equals("true"));
        check("STRING is case-insensitive", run(str, "USE EQUALS TO COMPARE THE STRING").equals("true"));
        check("TYPE good explanation -> true",
                run(typ, "integer division drops the decimal, cast to double").equals("true"));
        check("TYPE needs cast/double/decimal (int + division only -> false)",
                run(typ, "int division is wrong here").equals("false"));
        check("LOGIC good explanation -> true",
                run(log, "loop uses <= so the index goes past the end").equals("true"));

        // ----- polymorphism -----
        System.out.println("--- Polymorphism ---");
        boolean allDifferent = true;
        boolean followUpsFilled = true;
        for (int i = 0; i < three.length; i++) {
            System.out.println(three[i].getCategory() + " -> " + three[i].getFollowUp());
            if (three[i].getFollowUp().length() == 0) {
                followUpsFilled = false;
            }
            for (int j = i + 1; j < three.length; j++) {
                if (three[i].getCategory().equals(three[j].getCategory())) {
                    allDifferent = false;
                }
            }
        }
        check("all categories differ", allDifferent);
        check("every follow-up is non-empty", followUpsFilled);

        // ----- data file sanity check (not the real FileManager) -----
        System.out.println("--- data/questions.txt ---");
        int total = 0, stringCount = 0, typeCount = 0, logicCount = 0;
        boolean fieldsOk = true, rangeOk = true, lineHitOk = true;
        try (BufferedReader in = new BufferedReader(new FileReader("data/questions.txt"))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.trim().length() == 0 || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split("\\|");
                if (parts.length != 6) {
                    fieldsOk = false;
                    continue;
                }
                total++;
                if (parts[0].equals("STRING")) stringCount++;
                if (parts[0].equals("TYPE")) typeCount++;
                if (parts[0].equals("LOGIC")) logicCount++;
                int bugLine = Integer.parseInt(parts[2]);
                String[] codeLines = parts[4].split("~~");
                String[] kw = parts[5].split(";");
                if (bugLine < 1 || bugLine > codeLines.length) {
                    rangeOk = false;
                }
                Bug b = make(parts[0], parts[1], parts[3], codeLines, bugLine, kw);
                if (b == null || !b.checkLine(bugLine)) {
                    lineHitOk = false;
                }
            }
        } catch (IOException e) {
            check("could read data/questions.txt (run from the member1 folder)", false);
        } catch (InvalidLineException e) {
            lineHitOk = false;
        }
        check("12 snippets", total == 12);
        check("4 STRING, 4 TYPE, 4 LOGIC", stringCount == 4 && typeCount == 4 && logicCount == 4);
        check("every line has exactly 6 fields", fieldsOk);
        check("every bugLine is within range", rangeOk);
        check("checkLine(bugLine) is true for all 12 built Bugs", lineHitOk);

        System.out.println();
        System.out.println("Passed: " + passed + "  Failed: " + failed);
    }
}
