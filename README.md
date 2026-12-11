# DutchBlitzScorer

**Stage 1 of 3 — core application and design patterns.**

A layered, in-memory monolithic Dutch Blitz score keeper for two to four players. The complete application will use one Spring Boot executable JAR and plain HTML/CSS/JavaScript served by the same JVM. Stage 1 implements the game logic; the REST endpoints, browser UI and final packaging are intentionally deferred to Stages 2 and 3.

## Setup

Requirements: JDK 19 (assignment specifies 19.0.1) and Maven 3.6.3 or newer. The POM uses Spring Boot 3.2.12, Java 19 and the standard Spring Boot web and test starters (JUnit 5). Maven needs access to its dependencies on the first build.

From the directory containing `pom.xml`:

```sh
java -version
mvn -version
mvn clean test
```

Open the directory as a Maven project in your IDE. The main class is `com.dutchblitzscorer.DutchBlitzScorerApplication`.

The Maven configuration is prepared for `mvn clean package` and `java -jar target/DutchBlitzScorer-1.0.0.jar`, but the REST API and UI are not yet implemented, and the Spring Boot build/startup has not been verified. These commands will be verified in Stage 3.

## Structure

```text
src/main/java/com/dutchblitzscorer/
  DutchBlitzScorerApplication.java   Spring Boot entry point and service wiring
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
src/test/java/                      JUnit 5 core tests
verification/                       Standalone core check and observed results
PROJECT_LOG.md                       Decisions, pattern locations, tests and refactoring
CONVERSATION_LOG.md                  Chronological conversation record
```

## Design patterns

| Pattern | Invocation | Benefit |
|---|---|---|
| Factory Method | `GameService.startGame` -> `GameCreator.createGame` | Centralizes construction of valid games and players. |
| Builder | `GameService.buildRound` -> `Round.Builder.addScore/build` | Builds complete immutable rounds with one score per player. |
| Strategy | `WinnerObserver.onScoresChanged` -> `WinningStrategy.findWinners` | Keeps the fixed 75-point highest-score rule separate and testable. |
| State | `Game.addRound` -> `GameState.validateAdd` | Encapsulates active/completed behavior without spreading status checks. |
| Command | `GameService.execute` -> `GameCommand.execute` | Encapsulates add, edit and delete operations. |
| Observer | `Game.notifyObservers` -> `WinnerObserver.onScoresChanged` | Reevaluates winners and state synchronously following every successful mutation. |
| Facade | `GameService` public use-case methods | Hides construction, validation, storage and command coordination from the future controller. |

## Stage 1 behavior

- One current game in memory. New valid setup replaces it; invalid setup preserves it.
- Two to four players; nonblank names (duplicates allowed), stable IDs for each game, distinct cards. Name-only setup assigns default cards in enum order.
- Scores are signed Java integers, exactly one entry per player. Totals are derived from history using `long` to avoid 32-bit cumulative overflow.
- The highest total at or above 75 wins. All tied highest players win. Completed games reject new rounds but permit any-round corrections.
- Edit any round without changing its number. Delete any round and renumber later rounds consecutively. Original last-round service methods remain compatibility aliases.
- Snapshot data is immutable. The single facade serializes whole operations to avoid interleaved mutations by future HTTP requests.

## Verification status

25 JUnit 5 test methods are supplied (22 service tests, 3 focused pattern tests). The JUnit suite has **not been run**: the authoring environment has JDK 21, no Maven or JUnit jars, and cannot resolve Maven Central. Core sources were compiled with `javac --release 19 -Xlint:all`, excluding the Spring Boot entry point, and 22 independent standalone scenarios passed. See `verification/STAGE1_RESULTS.txt`. The standalone check is not a substitute for the Maven/JUnit suite, HTTP testing or UI verification.

Optional reproduction with a POSIX shell and JDK 19 or newer, without Maven:

```sh
mkdir -p target/core-check
find src/main/java -name '*.java' ! -name DutchBlitzScorerApplication.java > target/core-sources.txt
javac --release 19 -Xlint:all -d target/core-check @target/core-sources.txt
javac --release 19 -cp target/core-check -d target/core-check verification/Stage1Smoke.java
java -cp target/core-check Stage1Smoke
```

## Next stage

Implement `GameController`, `ApiExceptionHandler`, request DTOs, strict JSON integer validation (reject fractional/string/boolean/out-of-range inputs), the documented REST endpoints plus agreed targeted round endpoints, and the Minimal Cream browser UI with minimal colored line-art card icons and charcoal leader crowns. Add REST tests. No additional runtime dependencies are planned.
