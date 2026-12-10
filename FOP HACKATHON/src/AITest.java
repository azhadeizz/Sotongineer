public class AITest {

    public static void main(String[] args) {
        AIHelper ai = new AIHelper();

        String prompt = "You are Sotong, a clueless junior Java student. "
                + "A senior just told you: 'Your loop uses i <= arr.length, so it goes one past the end.' "
                + "React in 2 short sentences, then ask one follow-up question.";

        try {
            String reply = ai.ask(prompt);
            System.out.println("Sotong: " + reply);
            AIHelper.log("TEST", reply);
        } catch (AIServiceException e) {
            // Fallback: the app keeps working without AI
            System.out.println("[AI offline] " + e.getMessage());
            System.out.println("Sotong: Ohh, so the last index is length - 1? Thanks senior!");
        }

        System.out.println("Program still running normally.");
    }
}