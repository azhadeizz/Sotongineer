/**
 * Advice
 * The feedback shown in the "My progress" card: a short summary of how the student is doing,
 * the bug type to practise next, and a few study tips.
 * It is made by the AI when online, or by PerformanceAdvisor's own rules when offline.
 */
public class Advice {

    private String summary;
    private String focus;      // category code to improve (STRING, TYPE, LOGIC, SYNTAX), or "" if none yet
    private String[] tips;
    private boolean aiOnline;

    public Advice(String summary, String focus, String[] tips, boolean aiOnline) {
        this.summary = summary;
        this.focus = focus;
        this.tips = tips;
        this.aiOnline = aiOnline;
    }

    public String getSummary() { return summary; }
    public String getFocus() { return focus; }
    public String[] getTips() { return tips; }
    public boolean isAiOnline() { return aiOnline; }
}
