/**
 * PerformanceAdvisor
 * Turns the student's attempts/correct counts into feedback.
 *
 *   Online : the AI writes a short summary and study tips (AIHelper.ask()).
 *   Offline: the same kind of feedback is written from fixed rules, so the card always works.
 *
 * The category to improve is always worked out here from the numbers (PlayerProgress), never taken
 * from the AI, so the advice cannot point at a category the student has not even tried.
 * The last AI answer is kept, so pressing the button again with no new answers costs no AI call.
 */
public class PerformanceAdvisor {

    private static final int MAX_TIPS = 4;

    private AIHelper helper;
    private Advice cached = null;
    private int cachedAttempts = -1;

    public PerformanceAdvisor(AIHelper helper) {
        this.helper = helper;
    }

    /**
     * Returns feedback for this progress snapshot. Never throws: any AI problem gives the offline advice.
     * Call it with a copy of the progress (PlayerProgress.copy()) so no lock is held during the AI call.
     */
    public synchronized Advice advise(PlayerProgress p, String userId) {
        int attempts = p.getTotalAttempts();
        if (attempts == 0) {
            return offlineAdvice(p);
        }
        if (cached != null && cachedAttempts == attempts) {
            return cached;                       // nothing new to talk about
        }
        if (helper != null && helper.isConfigured()) {
            try {
                String reply = helper.ask(buildPrompt(p));
                AIHelper.log(userId, reply);
                Advice fromAi = parseReply(reply, p);
                if (fromAi != null) {
                    cached = fromAi;
                    cachedAttempts = attempts;
                    return fromAi;
                }
                System.out.println("AI feedback reply was not in the expected format: using the offline advice.");
            } catch (AIServiceException e) {
                System.out.println("AI feedback unavailable (" + e.getMessage() + "): using the offline advice.");
            }
        }
        return offlineAdvice(p);
    }

    // ---------- 1) the prompt ----------

    static String buildPrompt(PlayerProgress p) {
        String table = "";
        String untried = "";
        for (int i = 0; i < PlayerProgress.CATEGORIES.length; i++) {
            String cat = PlayerProgress.CATEGORIES[i];
            if (p.getAttempts(cat) == 0) {
                if (!cat.equals("SYNTAX")) {                 // SYNTAX has no questions yet
                    untried += (untried.isEmpty() ? "" : ", ") + label(cat);
                }
                continue;
            }
            int percent = (int) Math.round(p.getRatio(cat) * 100);
            table += "- " + label(cat) + ": " + p.getCorrect(cat) + " correct out of " + p.getAttempts(cat)
                    + " (" + percent + "%) - " + describe(cat) + "\n";
        }
        String weakest = p.getWeakestCategory();
        return "You are a friendly Java tutor at a Malaysian university. A first-year student has been practising "
             + "by finding bugs in short Java programs and explaining them.\n\n"
             + "Their results so far:\n" + table
             + "Bug types not tried yet: " + (untried.isEmpty() ? "none" : untried) + "\n"
             + "Their weakest bug type is: " + (weakest == null ? "none" : label(weakest)) + "\n\n"
             + "Rules:\n"
             + "- Talk to the student as 'you'. Be warm and honest, in simple English.\n"
             + "- Use only the numbers above. Do not invent scores.\n"
             + "- If they have answered fewer than 5 questions in total, say it is still early.\n"
             + "- Tips must be concrete things to do or check when reading code, about the weakest bug type first.\n\n"
             + "Reply in EXACTLY this format, plain text, no markdown, no backticks:\n"
             + "SUMMARY: 2 or 3 sentences on how they are doing and what they do well.\n"
             + "TIPS:\n"
             + "- first tip, one sentence\n"
             + "- second tip, one sentence\n"
             + "- third tip, one sentence";
    }

    // ---------- 2) check the reply ----------

    /** Returns the advice, or null if the reply has no usable SUMMARY. */
    static Advice parseReply(String reply, PlayerProgress p) {
        if (reply == null) {
            return null;
        }
        String text = reply.replace("\r", "");
        if (text.indexOf('\n') < 0 && text.indexOf("\\n") >= 0) {
            text = text.replace("\\n", "\n");                    // JSON escapes left in a one-line reply
        }
        int s = text.indexOf("SUMMARY:");
        if (s == -1) {
            return null;
        }
        int t = text.indexOf("TIPS:", s);
        String summary = (t == -1) ? text.substring(s + 8) : text.substring(s + 8, t);
        summary = summary.replace("\n", " ").replace("*", "").trim();
        if (summary.length() < 10) {
            return null;
        }

        String[] tips = new String[MAX_TIPS];
        int tipCount = 0;
        if (t != -1) {
            String[] lines = text.substring(t + 5).split("\n");
            for (int i = 0; i < lines.length && tipCount < MAX_TIPS; i++) {
                String line = lines[i].replace("*", "").trim();
                if (line.startsWith("-") || line.startsWith("\u2022")) {
                    line = line.substring(1).trim();
                }
                if (line.length() >= 5) {
                    tips[tipCount] = line;
                    tipCount++;
                }
            }
        }
        String focus = p.getWeakestCategory();
        String[] result = new String[tipCount];
        for (int i = 0; i < tipCount; i++) {
            result[i] = tips[i];
        }
        if (tipCount == 0) {
            result = tipsFor(focus);
        }
        return new Advice(summary, focus == null ? "" : focus, result, true);
    }

    // ---------- 3) offline rules ----------

    static Advice offlineAdvice(PlayerProgress p) {
        int attempts = p.getTotalAttempts();
        if (attempts == 0) {
            return new Advice("You have not answered any snippet yet. Find Sotong's bug, explain it, "
                    + "and your feedback will show up here.", "", new String[0], false);
        }
        int percent = (int) Math.round(100.0 * p.getTotalCorrect() / attempts);
        String weakest = p.getWeakestCategory();
        String strongest = null;
        for (int i = 0; i < PlayerProgress.CATEGORIES.length; i++) {
            String cat = PlayerProgress.CATEGORIES[i];
            if (p.getAttempts(cat) > 0 && (strongest == null || p.getRatio(cat) > p.getRatio(strongest))) {
                strongest = cat;
            }
        }
        String summary = "You have answered " + attempts + " snippet" + (attempts == 1 ? "" : "s") + " and got "
                + p.getTotalCorrect() + " right (" + percent + "%).";
        if (attempts < 5) {
            summary += " It is still early, so keep practising to see a clearer picture.";
        }
        if (strongest != null && weakest != null && !strongest.equals(weakest)) {
            summary += " You are strongest at " + label(strongest) + " and need the most practice with "
                    + label(weakest) + ".";
        } else if (weakest != null) {
            summary += " So far you need the most practice with " + label(weakest) + ".";
        }
        return new Advice(summary, weakest == null ? "" : weakest, tipsFor(weakest), false);
    }

    private static String[] tipsFor(String category) {
        if ("STRING".equals(category)) {
            return new String[] {
                "Whenever you see == or != between two Strings, ask yourself: do I want the same object, or the same text?",
                "Use equals() to compare the text of Strings, and try to say why == can fail even when both look identical."
            };
        }
        if ("TYPE".equals(category)) {
            return new String[] {
                "Check the types on both sides of a / : two ints divide as integers and the decimal part is thrown away.",
                "Putting the result into a double does not help if the division already happened; cast one operand first."
            };
        }
        if ("LOGIC".equals(category)) {
            return new String[] {
                "For every loop, trace the first and the last round on paper and check the start value and the end condition.",
                "At each comparison, test the boundary value itself: should it be < or <=, > or >=?"
            };
        }
        if ("SYNTAX".equals(category)) {
            return new String[] {
                "Read the compiler message, then check the line above it too, because errors are often reported one line late."
            };
        }
        return new String[0];
    }

    // ---------- helpers ----------

    static String label(String cat) {
        if (cat.equals("STRING")) return "String comparison";
        if (cat.equals("TYPE")) return "Type mismatch";
        if (cat.equals("LOGIC")) return "Logic";
        if (cat.equals("SYNTAX")) return "Syntax";
        return cat;
    }

    private static String describe(String cat) {
        if (cat.equals("STRING")) return "comparing Strings with == instead of equals()";
        if (cat.equals("TYPE")) return "integer division or casts that lose the decimal part";
        if (cat.equals("LOGIC")) return "loop ranges, off-by-one errors and wrong comparison operators";
        return "compile errors";
    }
}
