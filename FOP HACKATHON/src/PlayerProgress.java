/**
 * PlayerProgress
 * Counts attempts and correct answers for each bug category, using two plain int arrays
 * indexed by category number (no HashMap). It holds one player's
 * progress (progress.txt).
 *
 * Owner: Member 2 (Data Layer)
 */
public class PlayerProgress {

    /** All category codes. The position in this array is the category number. */
    public static final String[] CATEGORIES = {"STRING", "TYPE", "LOGIC", "SYNTAX"};

    private int[] attempts = new int[CATEGORIES.length];
    private int[] correct = new int[CATEGORIES.length];

    /** An independent copy, so another thread can read it while the original keeps changing. */
    public PlayerProgress copy() {
        PlayerProgress c = new PlayerProgress();
        for (int i = 0; i < CATEGORIES.length; i++) {
            c.attempts[i] = attempts[i];
            c.correct[i] = correct[i];
        }
        return c;
    }

    /** Returns the position of a category code in CATEGORIES, or -1 if it is unknown. */
    public static int indexOf(String category) {
        for (int i = 0; i < CATEGORIES.length; i++) {
            if (CATEGORIES[i].equals(category)) {
                return i;
            }
        }
        return -1;
    }

    /** Records one answer. Unknown categories are ignored. */
    public void record(String category, boolean wasCorrect) {
        int i = indexOf(category);
        if (i == -1) {
            return;
        }
        attempts[i]++;
        if (wasCorrect) {
            correct[i]++;
        }
    }

    /** Sets both counts for one category (used when loading from a file). */
    public void set(String category, int attemptCount, int correctCount) {
        int i = indexOf(category);
        if (i != -1) {
            attempts[i] = attemptCount;
            correct[i] = correctCount;
        }
    }

    public int getAttempts(String category) {
        int i = indexOf(category);
        return (i == -1) ? 0 : attempts[i];
    }

    public int getCorrect(String category) {
        int i = indexOf(category);
        return (i == -1) ? 0 : correct[i];
    }

    /** Correct ratio from 0.0 to 1.0. A category with no attempts returns 0.0. */
    public double getRatio(String category) {
        int a = getAttempts(category);
        if (a == 0) {
            return 0.0;
        }
        return (double) getCorrect(category) / a;
    }

    /** Total attempts across every category. */
    public int getTotalAttempts() {
        int total = 0;
        for (int i = 0; i < attempts.length; i++) {
            total += attempts[i];
        }
        return total;
    }

    /** Total correct answers across every category. */
    public int getTotalCorrect() {
        int total = 0;
        for (int i = 0; i < correct.length; i++) {
            total += correct[i];
        }
        return total;
    }

    /**
     * The attempted category with the lowest correct ratio, or null if nothing has been attempted.
     * Used by the progress feedback: "you struggle most with ...".
     */
    public String getWeakestCategory() {
        String weakest = null;
        double lowest = 2.0; // higher than any real ratio
        for (int i = 0; i < CATEGORIES.length; i++) {
            if (attempts[i] > 0 && getRatio(CATEGORIES[i]) < lowest) {
                lowest = getRatio(CATEGORIES[i]);
                weakest = CATEGORIES[i];
            }
        }
        return weakest;
    }

    /** One readable line per category, e.g. "STRING  3/4 correct (75%)". */
    public String summary() {
        String text = "";
        for (int i = 0; i < CATEGORIES.length; i++) {
            int percent = (int) Math.round(getRatio(CATEGORIES[i]) * 100);
            text += CATEGORIES[i] + "  " + correct[i] + "/" + attempts[i] + " correct (" + percent + "%)\n";
        }
        return text;
    }
}
