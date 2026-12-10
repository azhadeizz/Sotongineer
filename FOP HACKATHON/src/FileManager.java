import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;

/**
 * FileManager
 * Reads and writes the app's .txt files, all kept in the data/ folder.
 * questions.txt (stored snippets), ai_questions.txt (snippets the AI wrote, same format)
 * and progress.txt (the player's attempts per category).
 *
 * questions.txt format, one snippet per line, fields separated by |
 *   CATEGORY|scenario|bugLine|sotongIntro|code lines joined by ~~|keywords joined by ;
 * Example:
 *   STRING|Matric Check|4|Senior, my matric checker is done!|String a = "U2100123";~~...|equals;compare;reference
 *
 * CATEGORY codes: STRING, TYPE, LOGIC, SYNTAX
 * A | inside code or text is written as {PIPE}, e.g. if (a {PIPE}{PIPE} b)
 * Lines starting with # and blank lines are ignored.
 *
 * Owner: Member 2 (Data Layer)
 */
public class FileManager {

    public static final String DATA_FOLDER = "data";
    public static final String QUESTIONS_FILE = DATA_FOLDER + "/questions.txt";
    public static final String PROGRESS_FILE = DATA_FOLDER + "/progress.txt";
    public static final String AI_QUESTIONS_FILE = DATA_FOLDER + "/ai_questions.txt";

    // ---------------- questions.txt ----------------

    /**
     * Loads every snippet from questions.txt, then every saved AI snippet from ai_questions.txt,
     * into a new QuestionBank. Creates a default questions.txt first if it does not exist.
     * A bad line in questions.txt stops the game (message says which line); a bad line in
     * ai_questions.txt is only skipped, because the AI wrote it and the game should still start.
     * @throws CorruptDataFileException if questions.txt cannot be read or parsed
     */
    public static QuestionBank loadQuestions() throws CorruptDataFileException {
        File file = new File(QUESTIONS_FILE);
        if (!file.exists()) {
            createDefaultQuestions();
        }

        QuestionBank bank = new QuestionBank();
        loadInto(bank, QUESTIONS_FILE, true);
        if (new File(AI_QUESTIONS_FILE).exists()) {
            loadInto(bank, AI_QUESTIONS_FILE, false);
        }
        return bank;
    }

    /** Reads one question file into the bank. strict=false skips bad lines instead of throwing. */
    private static void loadInto(QuestionBank bank, String path, boolean strict) throws CorruptDataFileException {
        int lineNumber = 0;
        try {
            BufferedReader reader = new BufferedReader(new FileReader(path));
            String line;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                try {
                    bank.add(parseQuestion(line, lineNumber, path));
                } catch (CorruptDataFileException e) {
                    if (strict) {
                        reader.close();
                        throw e;
                    }
                    System.out.println("Skipped a bad line: " + e.getMessage());
                }
            }
            reader.close();
        } catch (IOException e) {
            if (strict) {
                throw new CorruptDataFileException("Cannot read " + path + ": " + e.getMessage());
            }
            System.out.println("Could not read " + path + ": " + e.getMessage());
        }
    }

    /** Overwrites questions.txt with every snippet in the bank. */
    public static void saveQuestions(QuestionBank bank) throws IOException {
        PrintWriter writer = new PrintWriter(new FileWriter(QUESTIONS_FILE));
        writer.println("# CATEGORY|scenario|bugLine|sotongIntro|code lines joined by ~~|keywords joined by ;");
        for (int i = 0; i < bank.getCount(); i++) {
            writer.println(toLine(bank.get(i)));
        }
        writer.close();
    }

    /** Adds one AI-written snippet to the end of ai_questions.txt (so it can be played again offline). */
    public static void appendAiQuestion(Bug b) throws IOException {
        new File(DATA_FOLDER).mkdirs();
        PrintWriter writer = new PrintWriter(new FileWriter(AI_QUESTIONS_FILE, true)); // true = append
        writer.println(toLine(b));
        writer.close();
    }

    // ---------------- progress.txt ----------------
    // Format, one category per line:  CATEGORY,attempts,correct   e.g.  STRING,4,2

    /**
     * Loads per-category counts from a progress file (progress.txt).
     * A missing file gives empty progress (all zeros) and is created, so a fresh install works.
     * @throws CorruptDataFileException if a line cannot be parsed (message says which line)
     */
    public static PlayerProgress loadProgress(String path) throws CorruptDataFileException {
        PlayerProgress progress = new PlayerProgress();
        File file = new File(path);
        if (!file.exists()) {
            try {
                saveProgress(progress, path);
            } catch (IOException e) {
                System.out.println("Warning: could not create " + path);
            }
            return progress;
        }

        int lineNumber = 0;
        try {
            BufferedReader reader = new BufferedReader(new FileReader(file));
            String line;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split(",");
                if (parts.length != 3) {
                    reader.close();
                    throw new CorruptDataFileException(path + " line " + lineNumber
                            + ": expected CATEGORY,attempts,correct");
                }
                String category = parts[0].trim().toUpperCase();
                if (PlayerProgress.indexOf(category) == -1) {
                    reader.close();
                    throw new CorruptDataFileException(path + " line " + lineNumber
                            + ": unknown category '" + category + "'");
                }
                int attempts;
                int correct;
                try {
                    attempts = Integer.parseInt(parts[1].trim());
                    correct = Integer.parseInt(parts[2].trim());
                } catch (NumberFormatException e) {
                    reader.close();
                    throw new CorruptDataFileException(path + " line " + lineNumber
                            + ": attempts and correct must be whole numbers");
                }
                if (attempts < 0 || correct < 0 || correct > attempts) {
                    reader.close();
                    throw new CorruptDataFileException(path + " line " + lineNumber
                            + ": correct (" + correct + ") must be between 0 and attempts (" + attempts + ")");
                }
                progress.set(category, attempts, correct);
            }
            reader.close();
        } catch (IOException e) {
            throw new CorruptDataFileException("Cannot read " + path + ": " + e.getMessage());
        }
        return progress;
    }

    /** Writes every category's counts to a progress file, overwriting it. */
    public static void saveProgress(PlayerProgress progress, String path) throws IOException {
        new File(DATA_FOLDER).mkdirs();
        PrintWriter writer = new PrintWriter(new FileWriter(path));
        writer.println("# CATEGORY,attempts,correct");
        for (int i = 0; i < PlayerProgress.CATEGORIES.length; i++) {
            String cat = PlayerProgress.CATEGORIES[i];
            writer.println(cat + "," + progress.getAttempts(cat) + "," + progress.getCorrect(cat));
        }
        writer.close();
    }

    // ---------------- helpers ----------------

    /** Turns one line of questions.txt into a Bug object of the right subclass. */
    private static Bug parseQuestion(String line, int lineNumber, String path) throws CorruptDataFileException {
        String[] parts = line.split("\\|");
        if (parts.length != 6) {
            throw new CorruptDataFileException(path + " line " + lineNumber
                    + ": expected 6 fields separated by |, found " + parts.length);
        }

        String category = parts[0].trim().toUpperCase();
        String scenario = decode(parts[1].trim());
        String intro = decode(parts[3].trim());
        String[] codeLines = parts[4].split("~~");
        String[] keywords = parts[5].split(";");
        for (int i = 0; i < codeLines.length; i++) {
            codeLines[i] = decode(codeLines[i]);
        }

        int bugLine;
        try {
            bugLine = Integer.parseInt(parts[2].trim());
        } catch (NumberFormatException e) {
            throw new CorruptDataFileException(path + " line " + lineNumber
                    + ": bug line '" + parts[2] + "' is not a number");
        }
        if (bugLine < 1 || bugLine > codeLines.length) {
            throw new CorruptDataFileException(path + " line " + lineNumber
                    + ": bug line " + bugLine + " is outside the " + codeLines.length + " code lines");
        }

        for (int i = 0; i < keywords.length; i++) {
            keywords[i] = decode(keywords[i].trim()).toLowerCase(); // decode first: {PIPE} must not be lowercased
        }

        Bug b = createBug(category, scenario, intro, codeLines, bugLine, keywords);
        if (b == null) {
            throw new CorruptDataFileException(path + " line " + lineNumber
                    + ": unknown category '" + category + "' (use STRING, TYPE, LOGIC or SYNTAX)");
        }
        return b;
    }

    /**
     * Creates the right Bug subclass for a category code. Returns null for an unknown code.
     * Public so other classes can use it too.
     */
    public static Bug createBug(String category, String scenario, String intro,
                                String[] codeLines, int bugLine, String[] keywords) {
        if (category.equals("STRING")) {
            return new StringComparisonBug(scenario, intro, codeLines, bugLine, keywords);
        } else if (category.equals("TYPE")) {
            return new TypeMismatchBug(scenario, intro, codeLines, bugLine, keywords);
        } else if (category.equals("LOGIC")) {
            return new LogicBug(scenario, intro, codeLines, bugLine, keywords);
        } else if (category.equals("SYNTAX")) {
            return new SyntaxBug(scenario, intro, codeLines, bugLine, keywords);
        }
        return null;
    }

    /** Turns a Bug back into one line of questions.txt. */
    private static String toLine(Bug b) {
        String code = "";
        for (int i = 0; i < b.getLineCount(); i++) {
            if (i > 0) {
                code += "~~";
            }
            code += encode(b.getCodeLines()[i]);
        }
        String keys = "";
        for (int i = 0; i < b.getKeywordCount(); i++) {
            if (i > 0) {
                keys += ";";
            }
            keys += encode(b.getKeywords()[i]);
        }
        return b.getCategory() + "|" + encode(b.getScenario()) + "|" + b.getBugLine() + "|"
                + encode(b.getSotongIntro()) + "|" + code + "|" + keys;
    }

    /** A | inside text would split the line, so it is saved as {PIPE}. Example: a || b -> a {PIPE}{PIPE} b */
    private static String encode(String text) {
        return text.replace("|", "{PIPE}");
    }

    /** Turns {PIPE} back into | after loading. */
    private static String decode(String text) {
        return text.replace("{PIPE}", "|");
    }

    /** Writes a starter questions.txt with one snippet per main category. */
    private static void createDefaultQuestions() {
        new File(DATA_FOLDER).mkdirs(); // make sure data/ exists on a fresh install
        try {
            PrintWriter writer = new PrintWriter(new FileWriter(QUESTIONS_FILE));
            writer.println("# CATEGORY|scenario|bugLine|sotongIntro|code lines joined by ~~|keywords joined by ;");
            writer.println("STRING|Matric Check|4|Senior, my matric checker is done! It says every matric is wrong though...|"
                    + "Scanner sc = new Scanner(System.in);~~String saved = \"U2100123\";~~String input = sc.nextLine();~~"
                    + "if (input == saved) {~~    System.out.println(\"Matric verified!\");~~} else {~~    System.out.println(\"Matric not found.\");~~}"
                    + "|equals;reference;compare;object;==");
            writer.println("TYPE|CGPA Calculator|3|Senior, I finished my CGPA calculator already! But my CGPA is always a whole number...|"
                    + "int totalPoints = 37;~~int totalCredits = 10;~~double cgpa = totalPoints / totalCredits;~~"
                    + "System.out.println(\"Your CGPA: \" + cgpa);"
                    + "|int;double;cast;division;decimal");
            writer.println("LOGIC|Nasi Lemak Order Total|4|Senior, my nasi lemak bill program crashes at the end, why ah?|"
                    + "double[] prices = {5.50, 2.00, 1.50};~~double total = 0;~~int i;~~for (i = 0; i <= prices.length; i++) {~~"
                    + "    total += prices[i];~~}~~System.out.println(\"Total: RM\" + total);"
                    + "|loop;length;index;<=;<;bounds");
            writer.close();
        } catch (IOException e) {
            System.out.println("Warning: could not create default " + QUESTIONS_FILE);
        }
    }
}
