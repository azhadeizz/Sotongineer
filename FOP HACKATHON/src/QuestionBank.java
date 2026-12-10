/**
 * QuestionBank
 * Stores every Bug (code snippet) in a plain array with a counter.
 * No ArrayList / HashMap: the array grows by hand when it is full.
 *
 * Owner: Member 2 (Data Layer)
 */
public class QuestionBank {

    private Bug[] bugs = new Bug[50];
    private int bugCount = 0;

    /** Adds a snippet. Doubles the array size when it is full. */
    public void add(Bug b) {
        if (bugCount == bugs.length) {
            Bug[] bigger = new Bug[bugs.length * 2];
            for (int i = 0; i < bugCount; i++) {
                bigger[i] = bugs[i];
            }
            bugs = bigger;
        }
        bugs[bugCount] = b;
        bugCount++;
    }

    /** Returns the snippet at an index, or null if the index is outside the bank. */
    public Bug get(int index) {
        if (index < 0 || index >= bugCount) {
            return null;
        }
        return bugs[index];
    }

    /** Number of snippets currently stored. */
    public int getCount() {
        return bugCount;
    }

    /** True when the bank has no snippets. */
    public boolean isEmpty() {
        return bugCount == 0;
    }

    /** Throws QuestionBankEmptyException if there is nothing to serve. */
    public void checkNotEmpty() throws QuestionBankEmptyException {
        if (bugCount == 0) {
            throw new QuestionBankEmptyException("The question bank is empty. Check that data/questions.txt has snippets.");
        }
    }

    /** Counts how many snippets belong to one category (e.g. "STRING"). */
    public int countByCategory(String category) {
        int count = 0;
        for (int i = 0; i < bugCount; i++) {
            if (bugs[i].getCategory().equals(category)) {
                count++;
            }
        }
        return count;
    }

    /** Returns the indexes of all snippets in one category, in an array of the exact size. */
    public int[] getIndexesByCategory(String category) {
        int[] result = new int[countByCategory(category)];
        int pos = 0;
        for (int i = 0; i < bugCount; i++) {
            if (bugs[i].getCategory().equals(category)) {
                result[pos] = i;
                pos++;
            }
        }
        return result;
    }

    /** Every scenario name in the bank, in an array of the exact size (the AI is told not to reuse them). */
    public String[] getScenarios() {
        String[] names = new String[bugCount];
        for (int i = 0; i < bugCount; i++) {
            names[i] = bugs[i].getScenario();
        }
        return names;
    }

    /** Linear search by scenario name (case-insensitive). Returns the index, or -1 if not found. */
    public int findByScenario(String scenario) {
        for (int i = 0; i < bugCount; i++) {
            if (bugs[i].getScenario().equalsIgnoreCase(scenario)) {
                return i;
            }
        }
        return -1;
    }

    /** Deletes the snippet at an index by shifting the rest left. Returns false if the index is invalid. */
    public boolean removeAt(int index) {
        if (index < 0 || index >= bugCount) {
            return false;
        }
        for (int i = index; i < bugCount - 1; i++) {
            bugs[i] = bugs[i + 1];
        }
        bugs[bugCount - 1] = null;
        bugCount--;
        return true;
    }
}
