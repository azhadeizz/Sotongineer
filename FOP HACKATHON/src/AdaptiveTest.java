import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;

/**
 * AdaptiveTest
 * Plain main-method test for PlayerProgress, AdaptiveEngine and the progress files (Member 2, Day 2).
 * Uses a separate test file, so the real data/progress.txt is never touched.
 */
public class AdaptiveTest {

    private static final String TEST_FILE = FileManager.DATA_FOLDER + "/progress_test.txt";

    public static void main(String[] args) throws Exception {
        QuestionBank bank = FileManager.loadQuestions();
        PlayerProgress progress = new PlayerProgress();
        AdaptiveEngine engine = new AdaptiveEngine(bank, progress);
        System.out.println("Loaded " + bank.getCount() + " snippets");

        // 1. New player: untried categories are served first, in order
        System.out.println("\n1. New player, first 3 picks:");
        for (int i = 0; i < 3; i++) {
            Bug b = engine.getNextBug();
            System.out.println("   " + b.getCategory() + " - " + b.getScenario());
            progress.record(b.getCategory(), true); // pretend the player got it right
        }

        // 2. Player is weak at TYPE: engine should keep serving TYPE
        progress.record("TYPE", false);
        progress.record("TYPE", false);
        System.out.println("\n2. After failing TYPE twice:");
        System.out.print(indent(progress.summary()));
        System.out.println("   Weakest = " + engine.pickCategory());
        System.out.println("   Next 3 picks (should all be TYPE, no repeats):");
        for (int i = 0; i < 3; i++) {
            Bug b = engine.getNextBug();
            System.out.println("   " + b.getCategory() + " - " + b.getScenario());
        }

        // 3. Save and reload
        FileManager.saveProgress(progress, TEST_FILE);
        PlayerProgress reloaded = FileManager.loadProgress(TEST_FILE);
        System.out.println("\n3. After save + reload: TYPE " + reloaded.getCorrect("TYPE") + "/"
                + reloaded.getAttempts("TYPE") + ", total " + reloaded.getTotalCorrect() + "/" + reloaded.getTotalAttempts());

        // 4. Weakest category (used by the progress feedback)
        System.out.println("4. Struggles most with: " + reloaded.getWeakestCategory());

        // 5. Missing file gives empty progress and creates the file
        new File(TEST_FILE).delete();
        PlayerProgress fresh = FileManager.loadProgress(TEST_FILE);
        System.out.println("5. Missing file -> total attempts " + fresh.getTotalAttempts()
                + ", file created: " + new File(TEST_FILE).exists());

        // 6. Corrupted progress files
        String[] badLines = {"STRING,4", "BANANA,1,1", "TYPE,two,1", "LOGIC,3,5"};
        System.out.println("6. Corrupt progress lines:");
        for (int i = 0; i < badLines.length; i++) {
            PrintWriter w = new PrintWriter(new FileWriter(TEST_FILE));
            w.println(badLines[i]);
            w.close();
            try {
                FileManager.loadProgress(TEST_FILE);
                System.out.println("   NOT CAUGHT: " + badLines[i]);
            } catch (CorruptDataFileException e) {
                System.out.println("   " + e.getMessage());
            }
        }

        // 7. Empty bank
        try {
            new AdaptiveEngine(new QuestionBank(), new PlayerProgress()).getNextBug();
        } catch (QuestionBankEmptyException e) {
            System.out.println("7. Empty bank: " + e.getMessage());
        }

        new File(TEST_FILE).delete();
        System.out.println("\nAll tests done.");
    }

    private static String indent(String text) {
        return "   " + text.replace("\n", "\n   ").trim() + "\n";
    }
}
