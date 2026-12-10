import java.io.BufferedReader;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.time.LocalDateTime;

/**
 * AIHelper
 * The ONLY class that talks to the AI. Every AI request goes through ask().
 *
 * - Reads the API key, endpoint URL and model name from config.txt
 * - Sends the request with java.net.HttpURLConnection
 * - Builds and parses JSON using only String methods (no libraries)
 * - Throws AIServiceException when the key or internet is unavailable
 * - log() saves every AI reply shown to a user into ai_log.txt
 *
 * config.txt format (one setting per line, key=value):
 *   API_KEY=your-real-key-here
 *   API_URL=https://api.ilmu.ai/v1/chat/completions
 *   MODEL=ilmu-glm-5.3-flash
 */
public class AIHelper {

    private static final String CONFIG_FILE = "config.txt";
    private static final String LOG_FILE = "ai_log.txt";

    private String apiKey;
    private String apiUrl;
    private String model;

    /** Loads settings from config.txt. Does not throw, so the program can start without AI. */
    public AIHelper() {
        try {
            BufferedReader reader = new BufferedReader(new FileReader(CONFIG_FILE));
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                int eq = line.indexOf('=');
                if (eq == -1 || line.startsWith("#")) {
                    continue;
                }
                String name = line.substring(0, eq).trim();
                String value = line.substring(eq + 1).trim();
                if (name.equals("API_KEY")) {
                    apiKey = value;
                } else if (name.equals("API_URL")) {
                    apiUrl = value;
                } else if (name.equals("MODEL")) {
                    model = value;
                }
            }
            reader.close();
        } catch (IOException e) {
            // config.txt missing: leave settings empty, ask() will throw AIServiceException
        }
    }

    /** True when config.txt gave an API key, URL and model, so ask() can at least be tried. */
    public boolean isConfigured() {
        return apiKey != null && !apiKey.isEmpty() && apiUrl != null && model != null;
    }

    /**
     * Sends one prompt to the AI and returns its reply as plain text.
     * @param prompt the full instruction for the AI
     * @return the AI's reply
     * @throws AIServiceException if the key is missing, there is no internet, or the server returns an error
     */
    public String ask(String prompt) throws AIServiceException {
        if (apiKey == null || apiKey.isEmpty() || apiUrl == null || model == null) {
            throw new AIServiceException("AI is not set up (check config.txt).");
        }

        // 1. Build the JSON request body by hand
        String body = "{"
                + "\"model\":\"" + escapeJson(model) + "\","
                + "\"messages\":[{\"role\":\"user\",\"content\":\"" + escapeJson(prompt) + "\"}],"
                + "\"max_tokens\":2000,"
                + "\"reasoning_effort\":\"low\""
                + "}";

        HttpURLConnection conn = null;
        try {
            // 2. Open the connection and set headers
            URL url = URI.create(apiUrl).toURL();
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + apiKey);
            conn.setConnectTimeout(10000);   // 10 seconds to connect
            conn.setReadTimeout(90000);      // 90 seconds: the model "thinks" before replying
            conn.setDoOutput(true);

            // 3. Send the body
            OutputStream out = conn.getOutputStream();
            out.write(body.getBytes("UTF-8"));
            out.close();

            // 4. Read the reply (error stream if the status is not 200)
            int status = conn.getResponseCode();
            InputStream in;
            if (status == 200) {
                in = conn.getInputStream();
            } else {
                in = conn.getErrorStream();
            }
            String response = readAll(in);

            if (status != 200) {
                throw new AIServiceException("AI server error " + status + ": " + shorten(response));
            }

            // 5. Pull the text out of the JSON
            return extractContent(response);

        } catch (IOException e) {
            // No internet, timeout, etc.
            throw new AIServiceException("Cannot reach the AI: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            // API_URL in config.txt is not a valid web address
            throw new AIServiceException("API_URL in config.txt is invalid: " + apiUrl);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    /**
     * Appends one AI reply to ai_log.txt. Call this for every reply you show to a user.
     * Format: timestamp|userId|reply
     */
    public static void log(String userId, String reply) {
        try {
            PrintWriter writer = new PrintWriter(new FileWriter(LOG_FILE, true)); // true = append
            String oneLine = reply.replace("\n", " ").replace("|", "/");
            writer.println(LocalDateTime.now() + "|" + userId + "|" + oneLine);
            writer.close();
        } catch (IOException e) {
            System.out.println("Warning: could not write to " + LOG_FILE);
        }
    }

    // ---------------- helper methods ----------------

    /** Reads everything from a stream into one String. */
    private String readAll(InputStream in) throws IOException {
        if (in == null) {
            return "";
        }
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            sb.append(line);
        }
        reader.close();
        return sb.toString();
    }

    /** Makes text safe to put inside a JSON string: escapes \ " newline tab. */
    private String escapeJson(String text) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\\') {
                sb.append("\\\\");
            } else if (c == '"') {
                sb.append("\\\"");
            } else if (c == '\n') {
                sb.append("\\n");
            } else if (c == '\r') {
                sb.append("\\r");
            } else if (c == '\t') {
                sb.append("\\t");
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * Finds "content":"..." in the reply and returns the text inside, un-escaped.
     * Reply looks like: {"choices":[{"message":{"role":"assistant","content":"Hello!"}}]}
     */
    private String extractContent(String json) throws AIServiceException {
        int choices = json.indexOf("\"choices\"");
        int key = json.indexOf("\"content\"", Math.max(choices, 0));
        if (key == -1) {
            throw new AIServiceException("Unexpected AI reply: " + shorten(json));
        }
        int colon = json.indexOf(':', key + 9);
        int start = json.indexOf('"', colon + 1);
        if (colon == -1 || start == -1) {
            throw new AIServiceException("Unexpected AI reply: " + shorten(json));
        }

        // Walk forward until the closing quote, handling escapes like \" \n \\ é
        StringBuilder sb = new StringBuilder();
        int i = start + 1;
        while (i < json.length()) {
            char c = json.charAt(i);
            if (c == '"') {
                break; // end of the string
            }
            if (c == '\\' && i + 1 < json.length()) {
                char next = json.charAt(i + 1);
                if (next == 'n') {
                    sb.append('\n');
                } else if (next == 't') {
                    sb.append('\t');
                } else if (next == 'r') {
                    // skip
                } else if (next == 'u' && i + 5 < json.length()) {
                    String hex = json.substring(i + 2, i + 6);
                    sb.append((char) Integer.parseInt(hex, 16));
                    i += 4;
                } else {
                    sb.append(next); // covers \" \\ \/
                }
                i += 2;
            } else {
                sb.append(c);
                i++;
            }
        }
        return sb.toString().trim();
    }

    /** Cuts long text so error messages stay readable. */
    private String shorten(String text) {
        if (text.length() > 150) {
            return text.substring(0, 150) + "...";
        }
        return text;
    }
}