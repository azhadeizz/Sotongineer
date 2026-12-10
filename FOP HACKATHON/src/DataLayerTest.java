import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;

/**
 * DataLayerTest
 * Plain main-method test for QuestionBank and FileManager (Member 2, Day 1).
 * Run it, read the output, then delete or keep it for the report screenshots.
 * SAFE: it backs up data/questions.txt first and puts it back at the end,
 * so Member 1's real snippets are never lost.
 */
public class DataLayerTest {

    public static void main(String[] args) throws Exception {
        // 0. Back up the real questions file (if any)
        String backup = readFile(FileManager.QUESTIONS_FILE);

        // 1. Fresh install: questions.txt is created automatically, then loaded
        new File(FileManager.QUESTIONS_FILE).delete();
        QuestionBank bank = FileManager.loadQuestions();
        System.out.println("1. Loaded " + bank.getCount() + " snippets from a fresh default file");

        // 2. Show one snippet as numbered lines (what the student sees)
        Bug b = bank.get(0);
        System.out.println("\n2. [" + b.getCategory() + "] " + b.getScenario());
        System.out.println("   Sotong: " + b.getSotongIntro());
        for (int i = 0; i < b.getLineCount(); i++) {
            System.out.println("   " + (i + 1) + " | " + b.getCodeLines()[i]);
        }
        System.out.println("   Bug is on line " + b.getBugLine() + ", checkLine(4) = " + b.checkLine(4));

        // 3. Search, filter by category
        System.out.println("\n3. findByScenario(\"cgpa calculator\") = index " + bank.findByScenario("cgpa calculator"));
        System.out.println("   LOGIC snippets: " + bank.countByCategory("LOGIC"));

        // 4. A snippet is added, save, reload
        String[] code = {"String name = null;", "System.out.println(name.length());"};
        String[] keys = {"null", "initialise", "object"};
        Bug added = FileManager.createBug("SYNTAX", "Name Length", "Senior, why it crash one?", code, 2, keys);
        bank.add(added);
        FileManager.saveQuestions(bank);
        QuestionBank reloaded = FileManager.loadQuestions();
        System.out.println("\n4. After add + save + reload: " + reloaded.getCount() + " snippets");

        // 5. Array growth: add 60 more (starts at 50 capacity)
        for (int i = 0; i < 60; i++) {
            reloaded.add(added);
        }
        System.out.println("5. After adding 60 more: " + reloaded.getCount() + " snippets (array grew past 50)");

        // 6. Delete
        reloaded.removeAt(0);
        System.out.println("6. After removeAt(0): " + reloaded.getCount() + ", first is now " + reloaded.get(0).getScenario());

        // 7. Empty bank exception
        try {
            new QuestionBank().checkNotEmpty();
        } catch (QuestionBankEmptyException e) {
            System.out.println("\n7. QuestionBankEmptyException: " + e.getMessage());
        }

        // 8. Corrupted file exception
        writeFile("STRING|Matric Check|1|intro|a;~~b|equals\nTYPE|Broken line with missing fields\n");
        try {
            FileManager.loadQuestions();
        } catch (CorruptDataFileException e) {
            System.out.println("8. CorruptDataFileException: " + e.getMessage());
        }
        writeFile("LOGIC|Loop|9|intro|a;~~b|loop\n");
        try {
            FileManager.loadQuestions();
        } catch (CorruptDataFileException e) {
            System.out.println("   CorruptDataFileException: " + e.getMessage());
        }

        // 9. Put the real questions file back and check it loads
        if (backup != null) {
            writeFile(backup);
            QuestionBank real = FileManager.loadQuestions();
            System.out.println("\n9. Restored the real questions file: " + real.getCount() + " snippets load fine");
        } else {
            new File(FileManager.QUESTIONS_FILE).delete();
            FileManager.loadQuestions();
            System.out.println("\n9. No real questions file existed, so the default one was recreated");
        }
        System.out.println("All tests done.");
    }

    /** Returns the whole file as one String, or null if it does not exist. */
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

    private static void writeFile(String content) throws IOException {
        PrintWriter w = new PrintWriter(new FileWriter(FileManager.QUESTIONS_FILE));
        w.print(content);
        w.close();
    }
}
