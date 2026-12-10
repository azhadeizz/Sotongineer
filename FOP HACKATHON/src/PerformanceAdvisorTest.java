/**
 * PerformanceAdvisorTest
 * Checks the progress feedback without internet: the offline rules, and parsing of hand-typed AI replies
 * (good, messy and bad). Run: java -cp out PerformanceAdvisorTest
 */
public class PerformanceAdvisorTest {
    static int passed = 0;
    static int failed = 0;

    static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS: " + name);
        } else {
            failed++;
            System.out.println("FAIL: " + name);
        }
    }

    public static void main(String[] args) {
        // a student who is good at STRING, weak at LOGIC, has not tried TYPE
        PlayerProgress p = new PlayerProgress();
        p.set("STRING", 4, 4);
        p.set("LOGIC", 5, 1);

        Advice off = PerformanceAdvisor.offlineAdvice(p);
        check("offline: focus is the weakest tried category", off.getFocus().equals("LOGIC"));
        check("offline: not marked as AI", !off.isAiOnline());
        check("offline: summary mentions the totals", off.getSummary().contains("9 snippets") && off.getSummary().contains("5 right"));
        check("offline: has tips", off.getTips().length >= 1);

        Advice none = PerformanceAdvisor.offlineAdvice(new PlayerProgress());
        check("no attempts: no focus, no tips", none.getFocus().equals("") && none.getTips().length == 0);

        String prompt = PerformanceAdvisor.buildPrompt(p);
        check("prompt: has the real numbers", prompt.contains("1 correct out of 5") && prompt.contains("4 correct out of 4"));
        check("prompt: lists untried types", prompt.contains("Type mismatch"));
        check("prompt: names the weakest", prompt.contains("weakest bug type is: Logic"));

        String good = "SUMMARY: You are great at String comparison but Logic needs work.\nTIPS:\n- Trace the first loop round.\n- Test boundary values.\n- Practise < versus <=.";
        Advice a = PerformanceAdvisor.parseReply(good, p);
        check("parse: good reply accepted", a != null && a.isAiOnline());
        check("parse: 3 tips", a != null && a.getTips().length == 3 && a.getTips()[1].equals("Test boundary values."));
        check("parse: focus comes from our numbers", a != null && a.getFocus().equals("LOGIC"));

        String messy = "**SUMMARY:** Doing okay overall, keep going!\r\n**TIPS:**\r\n* Read the loop condition aloud.\r\n• Check edge values.";
        a = PerformanceAdvisor.parseReply(messy, p);
        check("parse: markdown and bullets are cleaned", a != null && a.getTips().length == 2
                && a.getTips()[0].equals("Read the loop condition aloud.") && a.getTips()[1].equals("Check edge values."));

        a = PerformanceAdvisor.parseReply("SUMMARY: Good progress so far, well done.", p);
        check("parse: missing TIPS falls back to our own tips", a != null && a.getTips().length >= 1);

        a = PerformanceAdvisor.parseReply("SUMMARY: Just one line of summary.\\nTIPS:\\n- tip number one here", p);
        check("parse: JSON-escaped one-line reply", a != null && a.getTips().length == 1);

        check("parse: no SUMMARY gives null", PerformanceAdvisor.parseReply("I think you are doing fine.", p) == null);
        check("parse: empty gives null", PerformanceAdvisor.parseReply("", p) == null);
        check("parse: null gives null", PerformanceAdvisor.parseReply(null, p) == null);

        // advise() with no AI configured must fall back and never throw
        PerformanceAdvisor adv = new PerformanceAdvisor(null);
        Advice f = adv.advise(p, "TEST");
        check("advise: no helper -> offline advice", !f.isAiOnline() && f.getFocus().equals("LOGIC"));

        PlayerProgress copy = p.copy();
        p.record("TYPE", true);
        check("copy: independent of the original", copy.getAttempts("TYPE") == 0 && p.getAttempts("TYPE") == 1);

        System.out.println("\n" + passed + " passed, " + failed + " failed");
    }
}
