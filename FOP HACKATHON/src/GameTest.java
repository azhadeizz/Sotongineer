import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;

/**
 * GameTest
 * Plain main-method test for GameService, AIService and ReviewResult (Member 2, Day 2).
 * Backs up the real data files first and restores them at the end.
 * With config.txt present it uses the real AI; without it, it tests offline mode.
 */
public class GameTest {

    private static final String[] FILES = {
        FileManager.QUESTIONS_FILE, FileManager.PROGRESS_FILE, FileManager.AI_QUESTIONS_FILE
    };

    public static void main(String[] args) throws Exception {
        String[] backups = new String[FILES.length];
        for (int i = 0; i < FILES.length; i++) {
            backups[i] = readFile(FILES[i]);
        }
        // start with empty progress so the results are predictable
        new File(FileManager.PROGRESS_FILE).delete();
        new File(FileManager.AI_QUESTIONS_FILE).delete();

        try {
            runTests();
        } finally {
            for (int i = 0; i < FILES.length; i++) {
                if (backups[i] != null) {
                    writeFile(FILES[i], backups[i]);
                } else {
                    new File(FILES[i]).delete();
                }
            }
            System.out.println("\nReal data files restored.");
        }
    }

    private static void runTests() throws Exception {
        GameService game = new GameService("TEST");
        System.out.println("Loaded " + game.getQuestionCount() + " snippets");

        // 1. Submit before any snippet
        try {
            game.submit(1, "something long enough");
        } catch (QuestionBankEmptyException e) {
            System.out.println("1. Submit too early: " + e.getMessage());
        }

        // 2. Correct line + good explanation
        Bug b = game.getNextBug();
        System.out.println("\n2. Snippet: [" + b.getCategory() + "] " + b.getScenario() + ", bug on line " + b.getBugLine());
        System.out.println("   Sotong: " + b.getSotongIntro());
        ReviewResult r = game.submit(b.getBugLine(), goodAnswer(b.getCategory()));
        print(r);

        // 3. Wrong line
        b = game.getNextBug();
        int wrong = (b.getBugLine() == 1) ? 2 : 1;
        System.out.println("\n3. Snippet: [" + b.getCategory() + "] " + b.getScenario() + ", answering line " + wrong);
        print(game.submit(wrong, goodAnswer(b.getCategory())));

        // 4. Right line, vague explanation
        b = game.getNextBug();
        System.out.println("\n4. Snippet: [" + b.getCategory() + "] " + b.getScenario() + ", vague answer");
        print(game.submit(b.getBugLine(), "this line looks a bit wrong to me"));

        // 5. Exceptions from Member 1's classes pass straight through
        try {
            game.submit(0, "something long enough");
        } catch (InvalidLineException e) {
            System.out.println("\n5. No line chosen: " + e.getMessage());
        }
        try {
            game.submit(99, "something long enough");
        } catch (InvalidLineException e) {
            System.out.println("   Line 99: " + e.getMessage());
        }
        try {
            game.submit(1, "short");
        } catch (EmptyExplanationException e) {
            System.out.println("   Short answer: " + e.getMessage());
        }

        // 6. Progress was saved after every answer: reload from disk
        GameService reloaded = new GameService("TEST");
        System.out.println("\n6. After restart, player progress:");
        System.out.print("   " + reloaded.getProgress().summary().trim().replace("\n", "\n   ") + "\n");

        // 7. The advice card works with the numbers just saved (offline rules, or the AI if config.txt exists)
        Advice advice = reloaded.getAdvice(reloaded.getProgress().copy());
        System.out.println("\n7. Advice (AI online: " + advice.isAiOnline() + ")");
        System.out.println("   " + advice.getSummary());
        System.out.println("   Practise next: " + advice.getFocus());

        // 8. Parsing the AI's reply format
        String[] p = AIService.parseReply("VERDICT: CORRECT\nREPLY: Ohhh I see now!\nFOLLOWUP: So I should use equals()?");
        System.out.println("\n8. parseReply -> [" + p[0] + "] [" + p[1] + "] [" + p[2] + "]");
        p = AIService.parseReply("Sorry, I just answered freely.");
        System.out.println("   no markers -> [" + p[0] + "] [" + p[1] + "] [" + p[2] + "]");
    }

    private static String goodAnswer(String category) {
        if (category.equals("STRING")) return "== compares the reference, use equals to compare the string text";
        if (category.equals("TYPE")) return "integer division drops the decimal, cast one int to double";
        if (category.equals("LOGIC")) return "the loop condition uses <= so the index goes past the boundary, use <";
        return "missing semicolon at the end of the line";
    }

    private static void print(ReviewResult r) {
        System.out.println("   line correct: " + r.isLineCorrect() + ", explanation correct: " + r.isExplanationCorrect()
                + ", passed: " + r.isPassed() + ", AI online: " + r.isAiOnline() + ", real line: " + r.getCorrectLine());
        System.out.println("   Sotong: " + r.getSotongReply());
        System.out.println("   Follow-up: " + r.getFollowUp());
    }

    private static String readFile(String path) throws IOException {
        File f = new File(path);
        if (!f.exists()) {
            return null;
        }
        BufferedReader r = new BufferedReader(new FileReader(f));
        String all = "";
        String line;
        while ((line = r.readLine()) != null) {
            all += line + "\n";
        }
        r.close();
        return all;
    }

    private static void writeFile(String path, String content) throws IOException {
        PrintWriter w = new PrintWriter(new FileWriter(path));
        w.print(content);
        w.close();
    }
}
