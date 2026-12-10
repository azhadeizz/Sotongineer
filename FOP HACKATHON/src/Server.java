import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Server
 * The "waiter": a small web server that connects the browser (frontend) to the Java backend.
 * Every handler only reads the request, calls GameService (the backend), and sends JSON back.
 *
 *   GET  /api/next      -> next snippet (written by the AI when online, from the stored bank otherwise)
 *   POST /api/submit    -> line + explanation, reviewed by AIService (AI online, keywords offline)
 *   GET  /api/progress  -> this player's attempts/correct per category
 *   GET  /api/summary   -> feedback on the player's progress (AI online, fixed rules offline)
 *
 * Owner: Member 3
 * Run from the project root folder:
 *   javac -d out src/*.java
 *   java -cp out Server
 */
public class Server {

    static final int PORT = 8080;
    static final String USER_ID = "student";
    static final Object LOCK = new Object();   // GameService is not thread-safe, so one request at a time

    static GameService game;
    static String startupError = null;         // set if a data file is corrupted when the server starts

    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        // One thread per request, so a slow AI answer does not freeze the page and its files
        server.setExecutor(r -> new Thread(r).start());

        server.createContext("/api/next", safe(Server::handleNext));
        server.createContext("/api/progress", safe(Server::handleProgress));
        server.createContext("/api/summary", safe(Server::handleSummary));
        server.createContext("/api/submit", safe(Server::handleSubmit));
        server.createContext("/", safe(Server::handleStatic));

        try {
            game = new GameService(USER_ID);   // loads questions and progress
        } catch (CorruptDataFileException e) {
            startupError = e.getMessage();
            System.out.println("Startup problem: " + e.getMessage());
        }

        if (!new File("config.txt").exists()) {
            System.out.println("No config.txt found: running in offline mode (stored questions, keyword grading).");
        } else {
            System.out.println("config.txt found: AI mode (AI writes the questions and grades the answers).");
        }
        server.start();
        System.out.println("Running at http://localhost:" + PORT);
    }

    // ---------------- helpers ----------------

    /** Wraps a handler so any unexpected crash becomes a clear JSON error instead of a dead page. */
    static HttpHandler safe(HttpHandler handler) {
        return ex -> {
            try {
                handler.handle(ex);
            } catch (Exception e) {
                System.out.println("Server error at " + ex.getRequestURI() + ": " + e);
                try {
                    sendError(ex, 500, "Something went wrong on the server. Please try again.");
                } catch (Exception ignored) {
                    // the reply was already started, nothing more we can do
                }
            } finally {
                ex.close();
            }
        };
    }

    // Sends any bytes back to the browser
    static void send(HttpExchange ex, int status, String type, byte[] data) throws IOException {
        ex.getResponseHeaders().add("Content-Type", type);
        ex.getResponseHeaders().add("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, data.length == 0 ? -1 : data.length);
        if (data.length > 0) {
            try (OutputStream os = ex.getResponseBody()) {
                os.write(data);
            }
        }
    }

    // Sends JSON text back to the browser
    static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        send(ex, status, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8));
    }

    // Sends {"error":"message"} with status 400 (bad input)
    static void sendError(HttpExchange ex, String message) throws IOException {
        sendError(ex, 400, message);
    }

    static void sendError(HttpExchange ex, int status, String message) throws IOException {
        sendJson(ex, status, "{\"error\":\"" + esc(message) + "\"}");
    }

    // Makes text safe to put inside a JSON string (quotes, backslashes, new lines, tabs)
    static String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "").replace("\t", "\\t");
    }

    // Reads the request body, e.g. "line=3&explanation=use%20equals"
    static String readBody(HttpExchange ex) throws IOException {
        return new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    // Finds the value of one field in a form body
    static String getField(String body, String name) {
        String[] pairs = body.split("&");
        for (int i = 0; i < pairs.length; i++) {
            String[] kv = pairs[i].split("=", 2);
            if (kv[0].equals(name)) {
                return kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            }
        }
        return "";
    }

    /** False (and an error is sent) if a data file was corrupted at startup. */
    static boolean ready(HttpExchange ex) throws IOException {
        if (startupError != null || game == null) {
            sendError(ex, startupError != null ? startupError : "The game did not start. Check the terminal.");
            return false;
        }
        return true;
    }

    /** False (and an error is sent) if the request is not a POST. */
    static boolean isPost(HttpExchange ex) throws IOException {
        if (!ex.getRequestMethod().equals("POST")) {
            sendError(ex, 405, "This address only accepts POST requests.");
            return false;
        }
        return true;
    }

    // ---------------- /api/next ----------------

    static void handleNext(HttpExchange ex) throws IOException {
        if (!ready(ex)) {
            return;
        }
        synchronized (LOCK) {
            try {
                Bug bug = game.getNextBug();
                String[] lines = bug.getCodeLines();

                StringBuilder sb = new StringBuilder();
                sb.append("{\"intro\":\"").append(esc(bug.getSotongIntro())).append("\"");
                sb.append(",\"scenario\":\"").append(esc(bug.getScenario())).append("\"");
                sb.append(",\"aiGenerated\":").append(game.isCurrentFromAi());
                sb.append(",\"lines\":[");
                for (int i = 0; i < bug.getLineCount(); i++) {
                    if (i > 0) {
                        sb.append(",");
                    }
                    sb.append("\"").append(esc(lines[i])).append("\"");
                }
                sb.append("]}");
                sendJson(ex, 200, sb.toString());
            } catch (QuestionBankEmptyException e) {
                sendError(ex, e.getMessage());
            }
        }
    }

    // ---------------- /api/submit ----------------

    static void handleSubmit(HttpExchange ex) throws IOException {
        if (!isPost(ex) || !ready(ex)) {
            return;
        }
        String body = readBody(ex);
        String lineText = getField(body, "line").trim();
        String explanation = getField(body, "explanation");

        // 0 means "no line chosen": the backend then throws InvalidLineException with a clear message
        int line = 0;
        if (!lineText.isEmpty()) {
            try {
                line = Integer.parseInt(lineText);
            } catch (NumberFormatException e) {
                line = 0;
            }
        }

        synchronized (LOCK) {
            try {
                ReviewResult r = game.submit(line, explanation);   // AI online, keywords offline; saves progress
                sendJson(ex, 200, "{\"correctLine\":" + r.getCorrectLine()
                        + ",\"passed\":" + r.isPassed()
                        + ",\"lineCorrect\":" + r.isLineCorrect()
                        + ",\"explanationCorrect\":" + r.isExplanationCorrect()
                        + ",\"aiOnline\":" + r.isAiOnline()
                        + ",\"sotongReply\":\"" + esc(r.getSotongReply()) + "\""
                        + ",\"followUp\":\"" + esc(r.getFollowUp()) + "\"}");
            } catch (InvalidLineException | EmptyExplanationException | QuestionBankEmptyException e) {
                sendError(ex, e.getMessage());
            }
        }
    }

    // ---------------- /api/progress and /api/stats ----------------

    static void handleProgress(HttpExchange ex) throws IOException {
        if (!ready(ex)) {
            return;
        }
        sendJson(ex, 200, progressJson(game.getProgress()));
    }

    /** [{"category":"STRING","attempts":4,"correct":2}, ...] for every category */
    static String progressJson(PlayerProgress p) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < PlayerProgress.CATEGORIES.length; i++) {
            String cat = PlayerProgress.CATEGORIES[i];
            if (i > 0) {
                sb.append(",");
            }
            sb.append("{\"category\":\"").append(cat).append("\"")
              .append(",\"attempts\":").append(p.getAttempts(cat))
              .append(",\"correct\":").append(p.getCorrect(cat)).append("}");
        }
        return sb.append("]").toString();
    }

    // ---------------- /api/summary ----------------

    static void handleSummary(HttpExchange ex) throws IOException {
        if (!ready(ex)) {
            return;
        }
        PlayerProgress snapshot;
        synchronized (LOCK) {
            snapshot = game.getProgress().copy();   // copy, so the AI call below does not hold the lock
        }
        Advice a = game.getAdvice(snapshot);

        StringBuilder sb = new StringBuilder();
        sb.append("{\"aiOnline\":").append(a.isAiOnline());
        sb.append(",\"attempts\":").append(snapshot.getTotalAttempts());
        sb.append(",\"summary\":\"").append(esc(a.getSummary())).append("\"");
        sb.append(",\"focus\":\"").append(esc(a.getFocus())).append("\"");
        sb.append(",\"tips\":[");
        String[] tips = a.getTips();
        for (int i = 0; i < tips.length; i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append("\"").append(esc(tips[i])).append("\"");
        }
        sb.append("]}");
        sendJson(ex, 200, sb.toString());
    }

    // ---------------- static files ----------------

    // Serves index.html, style.css, app.js from the frontend folder
    static void handleStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.equals("/")) {
            path = "/index.html";
        }
        Path file;
        try {
            Path base = Paths.get("frontend").toAbsolutePath().normalize();
            file = base.resolve(path.substring(1)).normalize();
            if (!file.startsWith(base) || !Files.isRegularFile(file)) {
                send(ex, 404, "text/plain", "Not found".getBytes(StandardCharsets.UTF_8));
                return;
            }
        } catch (InvalidPathException e) {
            send(ex, 404, "text/plain", "Not found".getBytes(StandardCharsets.UTF_8));
            return;
        }
        String type = "text/html; charset=utf-8";
        if (path.endsWith(".css")) type = "text/css; charset=utf-8";
        else if (path.endsWith(".js")) type = "application/javascript; charset=utf-8";
        else if (path.endsWith(".png")) type = "image/png";
        else if (path.endsWith(".svg")) type = "image/svg+xml";
        else if (path.endsWith(".ico")) type = "image/x-icon";
        send(ex, 200, type, Files.readAllBytes(file));
    }
}


/*run all:

javac -d out src/*.java
java -cp out Server

stop: ctrl + C
*/