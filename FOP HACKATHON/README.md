# Sotongineer

Java backend + HTML/CSS/JavaScript frontend. Needs JDK 17 or newer.

## Run
From this folder (the one containing `src`, `frontend` and `data`):

    javac -d out src/*.java
    java -cp out Server

Then open http://localhost:8080 in your browser. Stop with Ctrl+C.
Restart the server after changing `config.txt` (it is read once at startup).

## AI (optional)
Create `config.txt` next to `src` (see `config.example.txt`) and put your API key in it.

| | With a working `config.txt` (online) | Without it, or AI unreachable (offline) |
|---|---|---|
| Questions | The AI writes a NEW program for your weakest bug type | A stored program is served |
| Grading | The AI judges your explanation and Sotong replies | Keyword check |
| Progress feedback | The AI summarises your performance and gives tips | Fixed-rule summary and tips |

If the AI fails for any reason the game falls back to offline behaviour for that step and never stops.
The reason is printed in the terminal that runs the server.
The page shows a badge on each program: "New program written by AI" or "Stored program".

## Data files (in `data/`)
`questions.txt` holds the stored programs. `progress.txt` is created and updated automatically.
`ai_questions.txt` is created automatically: every program the AI writes is saved there (same format as
`questions.txt`) and is reused as a stored program when offline. Delete a bad line from it any time.
`ai_log.txt` (project root) records every AI reply.

## Tests (no internet needed)
    java -cp out Member1Test
    java -cp out QuestionGeneratorTest
    java -cp out PerformanceAdvisorTest
