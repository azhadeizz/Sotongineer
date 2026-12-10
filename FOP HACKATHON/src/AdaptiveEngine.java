/**
 * AdaptiveEngine
 * Picks the next snippet for the player:
 *   1. Find the category with the lowest correct ratio (a category with no attempts counts as lowest)
 *   2. Pick a snippet from that category that was not served recently
 *   3. If every snippet in that category was recent, pick any of them
 *   4. If the bank is empty, throw QuestionBankEmptyException
 * Only categories that actually have snippets in the bank are considered.
 *
 * Owner: Member 2 (Adaptive Engine)
 */
public class AdaptiveEngine {

    private static final int RECENT_SIZE = 3; // how many recent snippets to avoid repeating

    private QuestionBank bank;
    private PlayerProgress progress;

    private int[] recent = new int[RECENT_SIZE]; // bank indexes of recently served snippets
    private int recentCount = 0;
    private int lastIndex = -1;

    public AdaptiveEngine(QuestionBank bank, PlayerProgress progress) {
        this.bank = bank;
        this.progress = progress;
    }

    /** Returns the next snippet to show, chosen from the player's weakest category. */
    public Bug getNextBug() throws QuestionBankEmptyException {
        bank.checkNotEmpty();

        String category = pickCategory();
        int[] indexes = bank.getIndexesByCategory(category);

        // Collect the snippets in this category that were not served recently
        int[] fresh = new int[indexes.length];
        int freshCount = 0;
        for (int i = 0; i < indexes.length; i++) {
            if (!isRecent(indexes[i])) {
                fresh[freshCount] = indexes[i];
                freshCount++;
            }
        }

        int chosen;
        if (freshCount > 0) {
            chosen = fresh[(int) (Math.random() * freshCount)];
        } else {
            chosen = indexes[(int) (Math.random() * indexes.length)];
        }

        markRecent(chosen);
        lastIndex = chosen;
        return bank.get(chosen);
    }

    /** Bank index of the snippet returned by the last getNextBug() call, or -1 if none yet. */
    public int getLastIndex() {
        return lastIndex;
    }

    /**
     * Chooses the category to practise next.
     * Untried categories come first; otherwise the lowest ratio wins,
     * and a tie goes to the category with fewer attempts.
     */
    public String pickCategory() {
        String best = null;
        for (int i = 0; i < PlayerProgress.CATEGORIES.length; i++) {
            String cat = PlayerProgress.CATEGORIES[i];
            if (bank.countByCategory(cat) == 0) {
                continue; // no snippets to serve in this category
            }
            if (progress.getAttempts(cat) == 0) {
                return cat; // never tried: always the weakest
            }
            if (best == null
                    || progress.getRatio(cat) < progress.getRatio(best)
                    || (progress.getRatio(cat) == progress.getRatio(best)
                        && progress.getAttempts(cat) < progress.getAttempts(best))) {
                best = cat;
            }
        }
        return best;
    }

    // ---------------- helpers ----------------

    /** True if this bank index is in the recent list. */
    private boolean isRecent(int index) {
        for (int i = 0; i < recentCount; i++) {
            if (recent[i] == index) {
                return true;
            }
        }
        return false;
    }

    /** Adds an index to the recent list, dropping the oldest when the list is full. */
    private void markRecent(int index) {
        if (recentCount < RECENT_SIZE) {
            recent[recentCount] = index;
            recentCount++;
        } else {
            for (int i = 0; i < RECENT_SIZE - 1; i++) {
                recent[i] = recent[i + 1];
            }
            recent[RECENT_SIZE - 1] = index;
        }
    }
}
