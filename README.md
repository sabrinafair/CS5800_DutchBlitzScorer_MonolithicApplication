# DutchBlitzScorer

**Stage 2 of 3 — core, REST API and browser UI implemented; final build verification pending.**

A single layered Spring Boot monolith for tracking scores in a physical Dutch Blitz game. All game data is in memory. The same JVM serves static HTML/CSS/JavaScript, SVG artwork, and REST requests; restarting clears the game. No database, external API, accounts, separate frontend or new application dependencies.

## Setup and run

Requirements: JDK 19 (assignment specifies 19.0.1) and Maven 3.6.3 or newer. Spring Boot 3.2.12, Java 19 and JUnit 5 are configured in `pom.xml`. The first Maven build requires dependency access.

Open the project directory in your IDE as a Maven project, or use a terminal in the directory containing `pom.xml`:

```sh
java -version
mvn -version
mvn clean test
mvn spring-boot:run
```

Open `http://localhost:8080/` in a browser. Stop the server with Ctrl+C.

To package and run the single executable JAR:

```sh
mvn clean package
java -jar target/DutchBlitzScorer-1.0.0.jar
```

These Maven commands are the intended workflow; they have **not yet been verified** in the authoring environment (Maven unavailable and Maven Central unreachable). Final build and live HTTP verification are Stage 3 tasks. Do not open `index.html` directly as it needs the REST API.

## Use

1. Select two to four players, enter names and choose distinct colored cards.
2. Start the game. Each player has zero points and no crown initially.
3. Add a round, enter signed integer scores in the table and save.
4. Edit or delete any round using the row controls. Delete requires confirmation; remaining rounds are renumbered.
5. Once any total reaches 75, the highest score wins (ties share the win). Adding rounds is disabled; corrections remain available and can reopen the game.
6. New game replaces the current game only when valid setup is submitted. Cancel preserves the old game.

The Minimal Cream UI uses Four-Card Accent title styling and transparent minimal line-art card symbols. A slim darker row above player names contains centered charcoal outline crowns for all tied highest totals after the first recorded round. The table never stacks columns. Long names truncate visually; unusual scores use table-only horizontal scrolling. Compact edit/delete buttons prioritize fitting all player columns on a phone.

## Project structure

```text
src/main/java/com/dutchblitzscorer/
  DutchBlitzScorerApplication.java   Spring Boot entry point and service wiring
  web/                              GameController, ApiExceptionHandler
  application/                      GameService facade, GameSnapshot, ScoreEntry
  domain/
    model/                          Game, Player, Round, Card, GameStatus
    factory/                        Factory Method
    strategy/                       Strategy
    state/                          State
    command/                        Command
    observer/                       Observer
    GameStore.java                  Storage interface
  infrastructure/                   InMemoryGameStore
src/main/resources/
  application.properties            Jackson JSON validation settings
  static/                           index.html, style.css, app.js, icons/*.svg
src/test/java/                      JUnit 5 core and MockMvc REST tests
verification/                       Core/browser checks, results and screenshots
PROJECT_LOG.md                       Decisions, patterns, tests and refactoring
CONVERSATION_LOG.md                  Conversation record
```

## REST API

All routes return the current snapshot on success (players, rounds, totals, status, winnerIds). Player IDs and round scores are serialized in JSON; map keys are strings in JSON. Invalid inputs return 400, absent games or nonexistent numbered rounds return 404, and disallowed operations (add after completion or edit/delete empty history) return 409. Errors from the controller use `{"message":"..."}`.

| Method | Path | Request body | Success |
|---|---|---|---|
| POST | `/api/game` | `{"names":["Alice","Bob"],"cards":["GREEN_PUMP","BLUE_PLOW"]}` | 201 |
| GET | `/api/game` | none | 200 |
| POST | `/api/game/rounds` | score entries below | 200 |
| PUT | `/api/game/rounds/{roundNumber}` | score entries below | 200 |
| DELETE | `/api/game/rounds/{roundNumber}` | none | 200 |
| PUT | `/api/game/rounds/last` | score entries below | 200 |
| DELETE | `/api/game/rounds/last` | none | 200 |

Score body: `{"scores":[{"playerId":1,"score":15},{"playerId":2,"score":-4}]}`. Exactly one signed 32-bit JSON integer score per player. Decimal, string, boolean, missing, duplicate and unknown entries are rejected. Omitting `cards` during setup assigns defaults in enum order, preserving the original name-only API. The four cards are GREEN_PUMP, BLUE_PLOW, RED_BUGGY and YELLOW_BUCKET. Duplicate player names are allowed; IDs remain distinct.

## Design patterns

| Pattern | Invocation | Benefit |
|---|---|---|
| Factory Method | `GameService.startGame` -> `GameCreator.createGame` | Centralizes construction of valid games and players. |
| Builder | `GameService.buildRound` -> `Round.Builder.addScore/build` | Builds complete immutable rounds with one score per player. |
| Strategy | `WinnerObserver.onScoresChanged` -> `WinningStrategy.findWinners` | Isolates the fixed 75-point highest-score rule. |
| State | `Game.addRound` -> `GameState.validateAdd` | Encapsulates active/completed behavior. |
| Command | `GameService.execute` -> `GameCommand.execute` | Encapsulates add, edit and delete operations. |
| Observer | `Game.notifyObservers` -> `WinnerObserver.onScoresChanged` | Reevaluates winners and state after successful mutations. |
| Facade | `GameController` -> `GameService` public methods | Hides construction, validation, storage and command coordination. |

Totals are derived from history using Java `long`; individual scores remain `int`. Snapshot data is immutable. Facade operations are synchronized to avoid interleaved mutations. No changes to existing Stage 1 Java code or the POM in Stage 2.

## Tests and verification

35 JUnit 5 test methods supplied: 25 core/pattern and 10 REST MockMvc methods covering all 14 acceptance criteria and approved changes. Maven/JUnit and Spring Boot startup have **not** been executed here. 22 standalone Java core scenarios passed again. JavaScript syntax check passed. 15 browser checks passed using scripted fetch responses and real frontend assets; 21 normal player-count/viewport combinations (2–4 players, 320–1024 px) fit, including inline inputs and centered crowns. This is not actual HTTP integration. See `verification/STAGE2_RESULTS.txt` and the two screenshots.

Optional standalone core check (POSIX shell, JDK 19+):

```sh
mkdir -p target/core-check
find src/main/java -name '*.java' ! -name DutchBlitzScorerApplication.java ! -path '*/web/*' > target/core-sources.txt
javac --release 19 -Xlint:all -d target/core-check @target/core-sources.txt
javac --release 19 -cp target/core-check -d target/core-check verification/Stage1Smoke.java
java -cp target/core-check Stage1Smoke
```

Optional browser check: `python verification/stage2_browser_check.py` requires Python Playwright and Chromium; set `CHROMIUM_PATH` to the Chromium executable if needed. These are authoring verification tools, not application dependencies or prerequisites to running the JAR. It uses inlined copies of actual static assets and scripted fetch responses, not a replacement backend.

## Next stage

Run full Maven/JUnit/MockMvc suite and actual Spring Boot HTTP/browser integration; review acceptance criteria and implementation against the amended UML; record genuine refactoring if needed; package and verify one executable JAR. No new functionality planned.
