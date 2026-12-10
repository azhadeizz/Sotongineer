/**
 * ReviewResult
 * Everything the screen needs after the player submits an answer:
 * whether the line and the explanation were right, the correct line,
 * Sotong's reply, his follow-up question, and whether the AI was online.
 *
 * Owner: Member 2 (AI)
 */
public class ReviewResult {

    private boolean lineCorrect;
    private boolean explanationCorrect;
    private int correctLine;
    private String sotongReply;
    private String followUp;
    private boolean aiOnline;

    public ReviewResult(boolean lineCorrect, boolean explanationCorrect, int correctLine,
                        String sotongReply, String followUp, boolean aiOnline) {
        this.lineCorrect = lineCorrect;
        this.explanationCorrect = explanationCorrect;
        this.correctLine = correctLine;
        this.sotongReply = sotongReply;
        this.followUp = followUp;
        this.aiOnline = aiOnline;
    }

    /** True only when the player chose the right line AND explained it well. */
    public boolean isPassed() {
        return lineCorrect && explanationCorrect;
    }

    public boolean isLineCorrect() { return lineCorrect; }
    public boolean isExplanationCorrect() { return explanationCorrect; }
    public int getCorrectLine() { return correctLine; }
    public String getSotongReply() { return sotongReply; }
    public String getFollowUp() { return followUp; }
    public boolean isAiOnline() { return aiOnline; }
}
