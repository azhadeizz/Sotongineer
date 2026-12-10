import java.io.IOException;

/**
 * GameService
 * The one class the server and the console menu call.
 * It loads the data files, serves snippets, reviews answers through AIService,
 * and saves progress after every answer.
 *
 * Where the next snippet comes from:
 *   Online  (config.txt has a working AI): the AI writes a NEW snippet for the player's weakest
 *           category. It is checked by QuestionGenerator, then saved to data/ai_questions.txt.
 *   Offline (no config.txt, no internet, or the AI reply is unusable): a stored snippet is served
 *           by the AdaptiveEngine, so the game never stops.
 *
 * Methods for the API:
 *   getNextBug()     -> GET  /api/next
 *   submit(...)      -> POST /api/submit
 *   getProgress()    -> GET  /api/progress
 *   getAdvisor()     -> GET  /api/summary
 *
 * Owner: Member 2
 */
public class GameService {

    /** Bug types the AI can write (SYNTAX bugs cannot compile, so the generator does not make them). */
    private static final String[] AI_CATEGORIES = {"STRING", "TYPE", "LOGIC"};
    private static final int AI_ATTEMPTS = 2;                 // tries when the AI reply is not usable
    private static final long AI_COOLDOWN_MS = 60 * 1000L;    // after the AI cannot be reached, stop trying for a minute

    private QuestionBank bank;
    private PlayerProgress progress;
    private AdaptiveEngine engine;
    private AIHelper helper;
    private AIService ai;
    private PerformanceAdvisor advisor;
    private Bug current;
    private boolean currentFromAi = false;
    private long aiPausedUntil = 0;
    private String userId;

    /**
     * Loads questions.txt, ai_questions.txt and progress.txt.
     * @throws CorruptDataFileException if a data file cannot be read (message says which line)
     */
    public GameService(String userId) throws CorruptDataFileException {
        this.userId = userId;
        this.bank = FileManager.loadQuestions();
        this.progress = FileManager.loadProgress(FileManager.PROGRESS_FILE);
        this.engine = new AdaptiveEngine(bank, progress);
        this.helper = new AIHelper();
        this.ai = new AIService(helper);
        this.advisor = new PerformanceAdvisor(helper);
    }

    /**
     * Picks the player's weakest category, then gets a snippet for it:
     * written by the AI when online, otherwise a stored one.
     */
    public Bug getNextBug() throws QuestionBankEmptyException {
        currentFromAi = false;
        String category = bank.isEmpty() ? null : engine.pickCategory();

        if (category != null && canGenerate(category)) {
            Bug generated = generate(category);
            if (generated != null) {
                current = generated;
                currentFromAi = true;
                return current;
            }
        }
        current = engine.getNextBug();    // stored snippet (also throws if the bank is empty)
        return current;
    }

    /** The snippet currently on screen, or null before the first getNextBug(). */
    public Bug getCurrentBug() {
        return current;
    }

    /** True if the snippet on screen was written by the AI (false: it came from the stored bank). */
    public boolean isCurrentFromAi() {
        return currentFromAi;
    }

    /**
     * Reviews the player's answer to the current snippet, then records and saves the result.
     * @throws InvalidLineException       no line chosen, or the line is outside the snippet
     * @throws EmptyExplanationException  explanation blank or too short
     * @throws QuestionBankEmptyException no snippet has been served yet
     */
    public ReviewResult submit(int chosenLine, String explanation)
            throws InvalidLineException, EmptyExplanationException, QuestionBankEmptyException {
        if (current == null) {
            throw new QuestionBankEmptyException("No snippet on screen yet. Ask Sotong for his code first.");
        }

        ReviewResult result = ai.review(current, chosenLine, explanation, userId);

        progress.record(current.getCategory(), result.isPassed());
        try {
            FileManager.saveProgress(progress, FileManager.PROGRESS_FILE);
        } catch (IOException e) {
            System.out.println("Warning: could not save progress: " + e.getMessage());
        }
        return result;
    }

    /** This player's attempts and correct answers per category. */
    public PlayerProgress getProgress() {
        return progress;
    }

    /** Writes the progress feedback (AI online, rules offline). Give it a copy of the progress. */
    public Advice getAdvice(PlayerProgress snapshot) {
        return advisor.advise(snapshot, userId);
    }

    /** Number of snippets in the bank (stored + AI-written). */
    public int getQuestionCount() {
        return bank.getCount();
    }

    // ---------------- AI question generation ----------------

    private boolean canGenerate(String category) {
        if (!helper.isConfigured() || System.currentTimeMillis() < aiPausedUntil) {
            return false;
        }
        for (int i = 0; i < AI_CATEGORIES.length; i++) {
            if (AI_CATEGORIES[i].equals(category)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Asks the AI for one new snippet. Returns null if it cannot be done, and says why in the console.
     * An unusable reply is retried once; an unreachable AI pauses generation for a minute.
     */
    private Bug generate(String category) {
        for (int attempt = 1; attempt <= AI_ATTEMPTS; attempt++) {
            String[] used = bank.getScenarios();
            try {
                String prompt = QuestionGenerator.buildPrompt(category, used, used.length);
                String reply = helper.ask(prompt);
                AIHelper.log(userId, reply);
                Bug bug = QuestionGenerator.parseReply(reply, category, used, used.length);

                bank.add(bug);                                   // later offline games can play it too
                try {
                    FileManager.appendAiQuestion(bug);
                } catch (IOException e) {
                    System.out.println("Warning: could not save the AI question: " + e.getMessage());
                }
                return bug;
            } catch (InvalidGeneratedQuestionException e) {
                System.out.println("AI question rejected (try " + attempt + "/" + AI_ATTEMPTS + "): " + e.getMessage());
            } catch (AIServiceException e) {
                System.out.println("AI question unavailable (" + e.getMessage() + "): using a stored question.");
                aiPausedUntil = System.currentTimeMillis() + AI_COOLDOWN_MS;
                return null;
            }
        }
        System.out.println("Using a stored question instead.");
        return null;
    }
}
