/**
 * AIService
 * Reviews the player's answer and produces Sotong's reaction.
 *
 * Flow:
 *   1. The backend checks the chosen line with bug.checkLine() (the AI never decides this)
 *   2. bug.checkExplanation() validates the text and gives the keyword verdict
 *   3. Online: AIHelper.ask() judges the explanation and writes Sotong's reply + follow-up
 *   4. Offline (AIServiceException): keep the keyword verdict, use a stock Sotong line
 *      and bug.getFollowUp() from the bug's own class
 * Every AI reply shown to the player is saved with AIHelper.log().
 *
 * Owner: Member 2 (AI)
 */
public class AIService {

    private AIHelper helper;

    // Stock replies for offline mode, one array per outcome
    private static final String[] OFFLINE_PASS = {
        "Ohhh, now I get it senior! I'm fixing it right now.",
        "Wah, that makes sense. No wonder my output was weird!",
        "Okay okay, I understand already. Thanks senior!"
    };
    private static final String[] OFFLINE_RIGHT_LINE_WEAK = {
        "Hmm, you pointed at the right line, but I still don't get WHY it's wrong...",
        "Yes, that line looks suspicious, but can you explain it more simply?"
    };
    private static final String[] OFFLINE_WRONG_LINE = {
        "Eh? But senior, that line looks fine to me... are you sure?",
        "Hmm, I tested that line already. I think the problem is somewhere else."
    };

    public AIService() {
        this.helper = new AIHelper();
    }

    /** Shares one AIHelper (and so one config.txt read) with the rest of the game. */
    public AIService(AIHelper helper) {
        this.helper = helper;
    }

    /**
     * Reviews one answer.
     * @param bug          the snippet being reviewed
     * @param chosenLine   the line the player picked (1-based)
     * @param explanation  the player's explanation
     * @param userId       who answered, for ai_log.txt
     * @throws InvalidLineException      if no line was chosen or it is outside the snippet
     * @throws EmptyExplanationException if the explanation is blank or too short
     */
    public ReviewResult review(Bug bug, int chosenLine, String explanation, String userId)
            throws InvalidLineException, EmptyExplanationException {

        // 1 + 2: the backend decides the line, and the bug class validates the text
        boolean lineCorrect = bug.checkLine(chosenLine);
        boolean keywordVerdict = bug.checkExplanation(explanation);

        // 3: try the AI
        try {
            String reply = helper.ask(buildPrompt(bug, chosenLine, lineCorrect, explanation));
            AIHelper.log(userId, reply);

            String[] parts = parseReply(reply);
            boolean aiVerdict;
            if (parts[0].equals("CORRECT")) {
                aiVerdict = true;
            } else if (parts[0].equals("WRONG")) {
                aiVerdict = false;
            } else {
                aiVerdict = keywordVerdict; // AI did not follow the format: trust the keywords
            }
            String followUp = parts[2].isEmpty() ? bug.getFollowUp() : parts[2];
            boolean explanationCorrect = lineCorrect && aiVerdict;
            return new ReviewResult(lineCorrect, explanationCorrect, bug.getBugLine(), parts[1], followUp, true);

        } catch (AIServiceException e) {
            System.out.println("AI grading unavailable (" + e.getMessage() + "): using keyword check.");
            // 4: offline fallback
            String reply;
            if (!lineCorrect) {
                reply = pick(OFFLINE_WRONG_LINE);
            } else if (keywordVerdict) {
                reply = pick(OFFLINE_PASS);
            } else {
                reply = pick(OFFLINE_RIGHT_LINE_WEAK);
            }
            boolean explanationCorrect = lineCorrect && keywordVerdict;
            return new ReviewResult(lineCorrect, explanationCorrect, bug.getBugLine(), reply, bug.getFollowUp(), false);
        }
    }

    /** Builds the instruction for the AI, including the code with line numbers. */
    private String buildPrompt(Bug bug, int chosenLine, boolean lineCorrect, String explanation) {
        String code = "";
        for (int i = 0; i < bug.getLineCount(); i++) {
            code += (i + 1) + ": " + bug.getCodeLines()[i] + "\n";
        }
        return "You are Sotong, a clueless but friendly junior Java student in Malaysia. "
                + "A senior is reviewing your code and explaining your bug.\n\n"
                + "Your code:\n" + code + "\n"
                + "The real bug is on line " + bug.getBugLine() + " (category: " + bug.getCategory() + ").\n"
                + "The senior pointed at line " + chosenLine + ", which is "
                + (lineCorrect ? "CORRECT" : "WRONG") + ".\n"
                + "The senior's explanation: \"" + explanation + "\"\n\n"
                + "Grading rules (be strict):\n"
                + "- VERDICT is CORRECT only if the explanation names the actual cause of the real bug "
                + "(for example: == compares references, integer division drops the decimal, the loop goes one past the end).\n"
                + "- Vague answers such as 'this line is wrong' or 'there is a bug here' are WRONG.\n"
                + "- If the senior picked the wrong line, VERDICT is WRONG.\n\n"
                + "Sotong's behaviour:\n"
                + "- Sotong NEVER explains the bug himself and never states the fix. He only reacts to what the senior said.\n"
                + "- If the explanation is vague, Sotong says he still doesn't understand WHY and asks the senior to explain.\n"
                + "- If the senior picked the wrong line, Sotong is confused because that line looks fine to him. "
                + "Do not hint where the real bug is.\n"
                + "- If the explanation is correct, Sotong is relieved and repeats the idea in his own simple words.\n\n"
                + "Reply in EXACTLY this format, plain text, no markdown, no backticks:\n"
                + "VERDICT: CORRECT or WRONG\n"
                + "REPLY: Sotong's reaction in 1-2 short sentences, casual Malaysian English.\n"
                + "FOLLOWUP: one short question Sotong asks. If VERDICT is CORRECT, check he understood. "
                + "If WRONG, ask the senior to explain more, without giving away the answer.";
    }

    /**
     * Splits the AI reply into {verdict, reply, followUp} using indexOf and substring.
     * If the markers are missing, the whole text becomes the reply and the verdict is "".
     */
    static String[] parseReply(String text) {
        String verdict = "";
        String reply = text.trim();
        String followUp = "";

        int v = text.indexOf("VERDICT:");
        int r = text.indexOf("REPLY:");
        int f = text.indexOf("FOLLOWUP:");

        if (v != -1) {
            int end = (r != -1) ? r : (f != -1 ? f : text.length());
            String raw = text.substring(v + 8, end).trim().toUpperCase();
            if (raw.startsWith("CORRECT")) {
                verdict = "CORRECT";
            } else if (raw.startsWith("WRONG")) {
                verdict = "WRONG";
            }
        }
        if (r != -1) {
            int end = (f != -1 && f > r) ? f : text.length();
            reply = text.substring(r + 6, end).trim();
        }
        if (f != -1) {
            followUp = text.substring(f + 9).trim();
        }
        return new String[] {verdict, reply, followUp};
    }

    /** Picks a random line from an array. */
    private String pick(String[] options) {
        return options[(int) (Math.random() * options.length)];
    }
}