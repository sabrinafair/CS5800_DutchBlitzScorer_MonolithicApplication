# DutchBlitzScorer — Living project log

## 2026-12-11 — Pre-implementation review

**Status:** Planning only. No application source code, tests, executable JAR, or refactoring has been produced yet. This log is intended to be updated during each implementation stage, not automatically between turns.

**Source specification:** `cs5800_monolith_dutchblitzscorer.docx` (all seven pages, UC-1–UC-6, AC-1–AC-14, class/sequence/component UML, design patterns, REST API). UI references: supplied violet glassmorphism scoreboard and photograph of four original Dutch Blitz card symbols.

### Original document baseline (superseded where noted in the latest decision entry)

- Java JDK 19.0.1, Spring Boot 3.2.x, Maven, JUnit 5, plain HTML/CSS/JS.
- One executable JAR, one JVM, one local HTTP server; static UI served by Spring Boot. In-memory storage only; restart clears game. No authentication, databases, external APIs, or separate frontend deployment.
- One current game, 2–4 players with stable IDs and nonblank names; a valid new game replaces the previous game only after validation.
- Each round contains exactly one signed integer score per player. Round history is authoritative; totals are derived. Invalid operations leave data unchanged.
- Highest total at or above 75 wins; tied leaders share the win. A completed game rejects additional rounds. Only the latest round may be edited/deleted, including after completion; corrections reevaluate winners and may reactivate the game.
- Five REST endpoints: POST /api/game, GET /api/game, POST /api/game/rounds, PUT /api/game/rounds/last, DELETE /api/game/rounds/last. HTTP 400 for invalid input, 404 for missing game, 409 for invalid state/no round. Success 200 or 201 for creation.

### New UI requirements from user

| ID | Requirement | Intended location | Reason |
|---|---|---|---|
| UI-1 | Each player selects their Dutch Blitz deck/card symbol after entering their name. | Static setup UI; proposed domain Player field and start-game request | Links each physical deck to a scoreboard column. |
| UI-2 | Transparent colored deck icon to the left of each name; four symbols based on provided image (green pump, blue plow, red buggy, yellow bucket). | Static SVG assets and scoreboard header | Quickly distinguishes players. |
| UI-3 | Crown to right of highest-scoring player's name; tied leaders each get a crown. | Static scoreboard renderer, derived from totals | Shows the current leader before a winner is declared. |
| UI-4 | Scoreboard has one column per player; visual inspiration is glassmorphism with a color theme selected before coding. | Static HTML/CSS/JS | Readable presentation and visual coherence. |

### Original proposed specification clarifications — resolved in the latest decision entry

1. Preserve the documented POST /api/game `{"names":["Alice","Bob"]}` contract. Add an optional parallel `cards` array, e.g. `{"names":["Alice","Bob"],"cards":["GREEN_PUMP","BLUE_PLOW"]}`; if omitted, assign distinct defaults in fixed order. Require an explicit card selection in the UI. Add `card` to Player and each player in GameSnapshot. Validate length and allowed symbols before replacing an existing game. Proposed: no duplicate cards in the same game. No new endpoint or feature beyond requested deck identity.
2. UC-4 and UC-5 refer to a chosen row, but all other requirements, API and UML restrict corrections to the most recent round. Proposed: show edit and delete controls only on the latest round.
3. Proposed: no leader crown before the first round; after a round exists, show a crown on every highest-total player, including zero/negative leaders. Crown is independent of the 75-point winner threshold. Removing all rounds hides the crowns again.
4. Proposed layout: player header, chronological round rows, totals at bottom, edit/delete icons on latest row, add-round form, status and new-game control; no additional functionality. Need theme selection (12 concepts in `theme-preview.html`) and confirmation of inline versus separate round-entry form.
5. Proposed allow duplicate display names (IDs and unique cards distinguish players); blank names remain invalid. No undocumented name restriction.

### Three implementation stages

| Stage | Scope | Verification |
|---|---|---|
| 1 | Maven project, game model, factory, builder, strategy, state, commands, observer, facade, in-memory store, domain/service tests | Core scoring, validation, state and pattern behavior |
| 2 | REST controller, exception handling, DTOs, static setup and scoreboard, deck assets, crown and round controls | REST contract, request/response validation and UI behavior |
| 3 | AC-1–AC-14 verification, edge cases, genuine refactoring, final setup docs and packaging | Maven test/package, JAR startup and local HTTP smoke test; manual browser checks for display |

### Design pattern traceability (planned, not implemented)

Paths relative to Java base package under `src/main/java/`.

| Pattern | Classes / location | Expected invocation | Benefit |
|---|---|---|---|
| Factory Method | `domain/factory/GameCreator.java`, `DutchBlitzGameCreator.java` | GameService.startGame -> creator.createGame | Centralizes initial game construction. |
| Builder | `domain/model/Round.java` nested Builder | GameService.addRound/editRound -> addScore/build | Validates complete immutable round construction. |
| Strategy | `domain/strategy/WinningStrategy.java`, `HighestScoreWinningStrategy.java` | WinnerObserver -> findWinners | Encapsulates the fixed winning rule and enables isolated tests. |
| State | `domain/state/GameState.java`, `ActiveState.java`, `CompletedState.java` | Game.addRound -> state.validateAdd | Isolates behavior based on current game state. |
| Command | `domain/command/GameCommand.java`, `AddRoundCommand.java`, `EditRoundCommand.java`, `DeleteRoundCommand.java` | GameService -> execute -> Game mutation | Encapsulates round modifications with no undo stack. |
| Observer | `domain/observer/GameObserver.java`, `WinnerObserver.java` | Game mutation -> notifyObservers -> WinnerObserver.onScoresChanged | Separates synchronous winner reevaluation from mutation. |
| Facade | `application/GameService.java` | GameController -> service use-case methods | Hides construction, storage, validation and command coordination from HTTP layer. |

### Acceptance test plan (not executed)

| AC | Expected coverage |
|---|---|
| AC-1 | Valid three-player setup and zero totals |
| AC-2 | Invalid counts/blank names rejected; existing game preserved |
| AC-3 | Positive, negative, zero scores |
| AC-4 | Cumulative totals derived across rounds |
| AC-5 | Snapshot and UI display names, history and totals |
| AC-6 | Edit latest round; retain number and recalculate |
| AC-7 | Delete latest round; recalculate |
| AC-8 | Edit/delete with empty history -> 409 and unchanged game |
| AC-9 | Reach 75+ and determine highest winner |
| AC-10 | Tied highest qualifying totals -> multiple winners |
| AC-11 | Completed game add -> 409 and unchanged scores |
| AC-12 | Edit and delete after completion can reactivate game |
| AC-13 | Valid new game replaces previous history |
| AC-14 | Missing/duplicate/unknown/non-integer entries rejected on add and edit |

Additional tests will cover requested card selection and leader rendering; distinguish automated Java/REST tests from manual UI verification. No browser testing dependency planned.

### Refactoring history

None yet. Each actual refactor will record stage/date, before, after, source files and methods/line references once stable, benefit, and test evidence. Design choices made before implementation will be recorded as decisions rather than refactoring.

### Files created this turn

- `PROJECT_LOG.md`: this living log.
- `CONVERSATION_LOG.md`: chronological conversation record (summarized assistant responses, user request transcribed).
- `theme-preview.html`: standalone static theme gallery, not application code; preliminary original line-art symbols, sample data only.

## 2026-12-11 — Theme and correction scope approved

**Status:** Still pre-implementation. User selected 07 Minimal Cream and accepted the previous recommendations except the latest-round-only correction restriction. User requested more faithful card artwork and visual style options. No application code, tests, or refactoring yet.

### Current approved requirements (override earlier proposals and original document where inconsistent)

- UI theme: Minimal Cream, with warm cream background and understated glass-like scoreboard. Final artwork style pending user choice. Use four recognizable, single-color symbols based on the reference photograph: green pump, blue plow, red buggy/carriage, yellow bucket. Show full cards in setup and transparent symbols in scoreboard headers.
- Explicit unique card selection in setup; optional parallel cards array for POST /api/game, default distinct cards for legacy name-only requests. Store card in Player and expose it in GameSnapshot. Duplicate names allowed; stable player IDs distinguish them.
- Leader crowns appear after the first recorded round for all players tied at the highest total, regardless of whether the winning threshold is reached. Hide crowns when no rounds remain. Use inline round score entry.
- Any recorded round can be edited or deleted, during active or completed games. All round rows have edit/delete controls. Validate the full replacement score set before changing history; recalculate totals, winners and state synchronously after every successful correction. No new rounds may be added while completed.

### Implementation decisions for expanded correction scope (proposed details; user approved feature, not exact endpoint/numbering choices)

- Add PUT /api/game/rounds/{roundNumber} and DELETE /api/game/rounds/{roundNumber}; keep the original /last endpoints as thin compatibility aliases using the same service logic. Return 404 for an unknown round in a nonempty history; retain 409 for empty history and 404 for missing game.
- Use sequential displayed round numbers; edits keep the selected number, and deletion renumbers subsequent rounds consecutively. Numbering is a presentation/order identifier, not a stable player ID. No new persistence or dependency.
- Update UML/API documentation in final project: GameController, GameService and Game expose targeted edit/delete operations; EditRoundCommand and DeleteRoundCommand carry the target round number; Builder constructs the immutable replacement; Observer, Strategy and State retain their original responsibilities. Existing patterns and architecture unchanged.
- Keep AC-1 through AC-14, including the original latest-round scenarios. Add tests for editing and deleting earlier/middle rounds, preserving other scores and order, renumbering, invalid targets/invalid score payloads leaving history unchanged, and earlier-round corrections after completion (including reactivation and changed/tied winners). Add manual UI checks that all rows have controls.

These are pre-code requirement and design changes, not refactoring.

## 2026-12-11 — Final icon style selection

- User selected option D (Minimal Line Art) for all four card symbols. Retain the recognizable reference silhouettes, original green/blue/red/yellow colors and transparent backgrounds for scoreboard icons; show the same artwork on cream cards during setup.
- Replace the previously proposed gold crown with a simple unfilled crown outline. Use the neutral dark charcoal text color by default, with no gold or decorative effects. Crown placement and tie behavior remain unchanged: to the right of each leading player's name after at least one round, including tied leaders.
- These are approved visual requirement changes before implementation, not refactoring. No application code or tests have been generated yet. Ready for Stage 1.

## 2026-12-11 — Stage 1 implemented: core and design patterns

**Status:** Core source complete and independently smoke-tested. Maven/JUnit execution and Spring Boot startup not verified in the authoring environment. REST and UI not yet implemented; no executable JAR delivered at this stage.

### Implementation steps and decisions

- Created Maven project `DutchBlitzScorer` (Spring Boot 3.2.12, Java release 19, standard Spring Boot web and test starters). Selected the 3.2.12 patch within the specified 3.2.x range. `DutchBlitzScorerApplication.java` wires a single shared facade and in-memory store with a Spring bean. Core code has no Spring dependencies.
- `domain/model/Player.java` is an immutable record with stable ID, trimmed nonblank name and card. `Card.java` defines the four deck choices. `DutchBlitzGameCreator.createGame` checks count/card list length; `Player` and `Game` enforce valid player fields and unique IDs/cards before the store is replaced. Duplicate names are allowed. Name-only calls assign defaults in enum order.
- `Round.java` stores immutable score maps; the nested builder rejects missing, duplicate, unknown or null scores. `application/ScoreEntry.java` preserves individual entries for validation rather than prematurely converting them to a map.
- `Game.totals()` derives scores entirely from round history. Implementation choice: use `long` totals, keeping individual scores as signed Java `int`, to avoid integer overflow with extreme negative scores. `GameSnapshot` copies all collections and contains immutable player/round objects; no mutable game object escapes the facade.
- `Game.editRound/deleteRound` implement the approved any-round scope. Round numbering is one-based and consecutive; edits retain the chosen number and deletion recreates subsequent immutable rounds with new display numbers. `GameService.editLastRound/deleteLastRound` delegate to targeted operations for compatibility. Invalid positive target in a nonempty history throws `NoSuchElementException`; empty history throws `IllegalStateException`; nonpositive round number throws `IllegalArgumentException`. Stage 2 maps these to 404, 409 and 400 respectively. Missing game throws `NoSuchElementException`.
- `GameService` public operations are synchronized so the future local HTTP server cannot interleave validation, mutation and snapshot generation. No additional concurrency framework or persistence.
- WinnerObserver is registered by the facade on successful creation and runs synchronously on all valid score mutations. `HighestScoreWinningStrategy` only returns the highest tied IDs when the highest total reaches 75; `Game.setOutcome` switches between ActiveState and CompletedState and clears winners on reactivation.
- REST JSON validation remains Stage 2 work: the Java type system limits `ScoreEntry` to integers, but HTTP parsing must explicitly reject non-integer JSON values and coercions. Browser display, crowns and card SVG artwork remain Stage 2 work. No extra runtime features added.

### Implemented pattern traceability

All paths relative to `src/main/java/com/dutchblitzscorer/`. Pattern-benefit comments are present in the source.

| Pattern | Definition | Actual invocation / benefit |
|---|---|---|
| Factory Method | `domain/factory/GameCreator.java`, `DutchBlitzGameCreator.java` | `application/GameService.startGame` calls `creator.createGame(names, cards)`; encapsulates validated creation. |
| Builder | `domain/model/Round.java` nested `Builder` | `GameService.buildRound` calls `addScore` and `build` for both add and edit; ensures completeness and immutable scores. |
| Strategy | `domain/strategy/WinningStrategy.java`, `HighestScoreWinningStrategy.java` | `domain/observer/WinnerObserver.onScoresChanged` calls `strategy.findWinners(game.totals())`; isolates threshold and tie logic. |
| State | `domain/state/GameState.java`, `ActiveState.java`, `CompletedState.java` | `domain/model/Game.addRound` calls `state.validateAdd`; `setOutcome` transitions state. Encapsulates add permission. |
| Command | `domain/command/GameCommand.java`, `AddRoundCommand.java`, `EditRoundCommand.java`, `DeleteRoundCommand.java` | `GameService.addRound/editRound/deleteRound` create command records, then private `execute` calls `command.execute()`; all modifications share a simple invocation. |
| Observer | `domain/observer/GameObserver.java`, `WinnerObserver.java` | `GameService.startGame` registers observer; `Game.addRound/editRound/deleteRound` call `notifyObservers`, invoking `onScoresChanged`; separates synchronous winner evaluation. |
| Facade | `application/GameService.java` | All use cases are exposed via the service; Spring wiring creates a single instance for the future controller. It hides internal patterns and storage. |

### Stage 1 tests and observed evidence

- `src/test/java/com/dutchblitzscorer/application/GameServiceTest.java`: 22 JUnit 5 methods covering AC-1 through AC-14 at the core layer (method names `ac01...` through `ac14...`), earlier-round corrections and renumbering, changed/tied winners after correction, invalid target preservation, card validation, default cards, missing game, immutable snapshots and overflow.
- `src/test/java/com/dutchblitzscorer/domain/DesignPatternsTest.java`: three focused JUnit 5 methods for Builder, Strategy and Observer; other patterns are exercised through the service tests.
- Observed execution: JDK 21 `javac --release 19 -Xlint:all` compiled all 23 non-Spring core source files without diagnostics. `verification/Stage1Smoke.java` compiled against the core and ran successfully: 22 of 22 standalone scenarios passed. Output is saved verbatim in `verification/STAGE1_RESULTS.txt`.
- Limitation: Maven is not installed, JUnit dependencies are not cached, and Maven Central DNS resolution failed. The Spring Boot entry point and Maven/JUnit test sources were not compiled or run with their real dependencies. No claim of a verified Maven build, JUnit pass, HTTP status, browser rendering or executable JAR is made. Run `mvn clean test` on a machine with Maven and access to dependencies.
- AC-5 is verified at snapshot data level, not browser display. AC-14 is verified at typed Java entry level, not non-integer JSON rejection. Both need the remaining REST/UI verification. All other original acceptance behaviors are covered in the core tests; HTTP status/error display still requires Stage 2/3 checks.

### Refactoring history — Stage 1

No formal before/after refactoring was performed: this was the initial implementation of the approved design. Shared builder and command execution, immutable snapshots, and compatibility delegation were implemented directly, not represented as refactoring. Record genuine before/after changes in later stages when they occur.

### Stage 2 handoff

Implement the REST controller, exception handler and request DTOs, strict JSON validation, targeted PUT/DELETE and original `/last` compatibility routes, and the agreed Minimal Cream UI. Add REST integration tests without adding runtime dependencies. The core facade and data contract are ready for integration. Stage 3 will run the full suite, verify UI acceptance criteria, review/refactor where useful and package the executable JAR.

## 2026-12-11 — Stage 2 visual planning: title and header alignment

- User requested multiple title styling options and slightly larger card icons in the scoreboard header, with proper spacing/alignment of the outline crowns.
- Prepared eight static title treatments in `dutchblitz-planning/title-preview.html`: Modern clean, Classic serif, Two-tone, Vintage game label, Soft lowercase, Editorial, Stacked modern and Four-card accent. Title choice is pending.
- Proposed Stage 2 CSS: 32 px transparent colored card symbols, 17 px charcoal outline crown, 5 px gaps, centered flex header group with a reserved crown slot for every player (blank for nonleaders), name wrapping when needed, and horizontal table scrolling on narrow screens. Preserve the Minimal Cream theme and tied-leader crown rules. Sizes may be adjusted during visual QA.
- Preview is static; no application code, acceptance criteria, architecture or design patterns changed. No refactoring performed.

## 2026-12-11 — Stage 2 visual planning: dedicated leader row

- User selected title option 08, Four-Card Accent: four small green, blue, red and yellow bars above the charcoal DutchBlitzScorer wordmark. Minimal Cream remains the theme.
- User replaced the in-name crown layout with a dedicated short, subtly shaded row immediately beneath the player-name header. Each leading player gets a centered, unfilled charcoal crown in their own column; nonleader cells remain empty. All tied leaders get crowns, and no crowns appear before the first round.
- Retain 32 px transparent minimal line-art card symbols to the left of player names, centered as a group. No crown slot in name headers. Proposed leader row height 25 px, 16 px crown, shade #ddd8ce; these dimensions and shade are implementation defaults subject to visual QA. Keep the leader row present even when empty for stable table alignment.
- Static selected design preview: `dutchblitz-planning/scoreboard-preview.html`. This supersedes the previous crown placement proposal. No application code, domain behavior, API, architecture or patterns changed; no refactoring performed.


## 2026-12-11 — Stage 2 visual planning: crown above names and mobile layout

- User requested moving the dedicated crown row above the player-name header, making it smaller, and ensuring the entire scoreboard fits phones without columns or cells wrapping onto extra lines. This supersedes the prior below-name crown placement and name-wrapping proposal.
- Proposed CSS defaults: fixed table layout and explicit round/action column widths; equal player columns; non-wrapping flex header groups with ellipsis for long names (full name retained in markup); desktop card icons 32 px, mobile 24 px, narrow phones 21 px; crown row 19 px desktop / 18 px mobile, charcoal outline crowns 13 px / 12 px respectively. Keep row visible even without leaders. Do not stack player columns. Normal scores should fit without horizontal scrolling; extremely narrow displays or exceptional score lengths may need table-only horizontal scrolling to keep data intact (exceptional score handling to be implemented/tested in Stage 2).
- Revised static `dutchblitz-planning/scoreboard-preview.html` and rendered `scoreboard-phone.png`. Chromium/Playwright checked four-player sample at 320, 360, 375, 390, 414, 768, and 1024 CSS px: no page/table horizontal overflow; name elements single-line; crowns centered within 0.6 CSS px of their column centers. Visually inspected 390 px screenshot. These are static-preview checks, not final application or physical-device tests.
- No Stage 1 source changes, REST/domain changes, or formal refactoring. Stage 2 must implement and validate the responsive layout including inline score inputs, touch controls, 2–4 players, long names, and exceptional scores.

## Stage 2 — REST API and responsive frontend (2026-12-11)

Status: implementation complete; real Spring Boot compilation/startup, JUnit/MockMvc execution and live HTTP integration remain unverified. All 26 original Java source/test files and `pom.xml` are byte-for-byte unchanged from Stage 1. No new application dependencies.

### Implementation locations and benefits

- `src/main/java/com/dutchblitzscorer/web/GameController.java` (lines 24–58): seven REST handlers, including original `/last` aliases and approved numbered-round operations. The controller invokes the existing `GameService` Facade, preserving the seven patterns and centralizing orchestration in the application layer.
- `GameController.java` (lines 60–83): explicit `JsonNode` checks for textual names/cards and exact signed 32-bit JSON integers. This avoids silent Jackson coercion and preserves duplicate score entries for domain validation. No game mutations before input is validated. Omitted cards retain legacy defaults; explicit null or invalid card lists are rejected.
- `web/ApiExceptionHandler.java`: controller advice maps invalid arguments to 400, missing game/round to 404, disallowed operations to 409, malformed JSON/path variables to 400. Returns a consistent `message` field. A successful new game returns 201.
- `src/main/resources/application.properties`: enables failure on trailing JSON tokens and duplicate JSON keys. No application dependency added.
- `src/main/resources/static/index.html`, `style.css`, `app.js`: one static frontend served by the existing Spring Boot process; no separate frontend server. `icons/*.svg` contains four approved minimal line-art symbols.
- `app.js` `renderSetupPlayers` (line 100), `updateCardChoices` (line 93): configure 2–4 players, retain names on count changes, require explicit distinct card selections. `showSetup` (line 140) and Cancel preserve current game until valid replacement.
- `app.js` `showScoreboard` (line 205): renders current snapshot, ordered columns, totals and winners; centered leader crowns are presentation-only derivations from server totals. The server remains authoritative for scoring and winning status. Crown row above names remains even when empty. `appendRound` (line 169), `beginEdit` (line 276), round-form submit: inline signed integer inputs and targeted edit/delete for any round; completed game retains correction controls. `request`/`mutate` (lines 56–91): shared REST and mutation error handling; double-submit guard, preserves editable values on failure. User names rendered with textContent, not injected HTML.
- `style.css` lines 24–41 and media queries (62–81): fixed table columns, responsive icon sizes, single-line truncated names, top 18–19 px crown row with 12–13 px charcoal outline crowns. Extreme numeric values may require table-only horizontal scrolling. Mobile action controls are compact; physical-device ergonomics remain unverified.
- `src/test/java/com/dutchblitzscorer/web/GameControllerTest.java`: 10 new MockMvc test methods covering all 14 original ACs at the REST level, plus any-round operations, card validation, missing/invalid IDs, strict malformed/decimal/string/boolean JSON rejection, unknown rounds and compatibility routes. Together with 25 existing JUnit methods, 35 tests supplied. Full Maven/JUnit execution pending.

### Refactoring and correction during Stage 2

- Before: initial frontend table wrapper used `overflow-x:auto` but no positioning context; absolutely positioned screen-reader-only labels in wide tables could extend the page horizontally. After: `style.css` line 24 `.table-wrap { position: relative; overflow-x: auto; ... }` contains those labels and preserves table-only overflow. Benefit: extreme scores no longer cause page-wide horizontal scrolling while accessibility labels are retained. Initial extreme-score browser check failed; retest passed. This is a layout defect fix, not a change to the domain architecture.
- No formal domain refactor was needed: Stage 1 facade, commands, state, observer, builder, factory and strategy were reused unchanged. Shared frontend helpers were introduced in the initial UI implementation, not claimed as before/after refactoring.

### Verification

- JDK 21 compiled core with `javac --release 19 -Xlint:all`; 22 standalone scenarios passed on rerun. Node `--check` passed for `app.js`.
- Actual frontend assets tested with Chromium/Playwright using scripted fetch responses (offline; HTML/CSS/JS inlined, image loading adapted to data URLs; actual local/HTTP navigation blocked). 15 browser checks passed, including 21 normal layout combinations: 2–4 players at 320, 360, 375, 390, 414, 768, 1024 CSS px. Checked setup/unique cards, zero totals, signed score entry, invalid input, tied leaders, any-round edit/delete, completion and reopening, error preservation, request payloads, no JS errors, centered crowns, no name wrapping, inline input fit and extreme-score overflow containment. Visual inspection of 390 px setup and scoreboard screenshots. This does not verify actual REST or Spring Boot.
- `verification/STAGE2_RESULTS.txt`, `stage2_browser_check.py`, `setup-phone.png`, `scoreboard-phone.png` included. Browser tools are optional verification-only, not runtime dependencies.
- Maven unavailable and Maven Central DNS unresolved in this environment. No verified executable JAR yet. Stage 3 must build/test with Maven and verify actual server/browser behavior. No additional user-facing functionality planned.

## Stage 3 — final source review, verification and delivery (2026-12-11)

Status: final source complete; executable Spring Boot JAR and full Maven/JUnit/live HTTP validation blocked by unavailable Maven/dependencies and unresolved Maven Central DNS. No substitute runtime or architectural change introduced. The actual application still uses one Spring Boot JVM/JAR, existing Maven POM and the same seven design patterns.

### Review and refinements

- Reviewed the Stage 2 source against the original specification and approved changes. `docs/FINAL_REVIEW.md` reconciles UC-1 through UC-6 and maps AC-1 through AC-14 to executed core evidence and supplied REST tests. `docs/class-diagram.puml`, `sequence-diagram.puml`, `component-diagram.puml` update the conceptual UML to reflect card selection, numbered corrections, immutable DTO, long totals and actual command/observer/state relationships. PlantUML sources are not rendered or tool-validated here.
- Refactoring 1: `src/main/resources/static/app.js`, `showScoreboard` and new `sizeScoreTable`. Before: table sizing inspected rendered score text; editable inputs replaced that text, so a wide round could lose its width while being edited. After: extracted a helper that calculates the width from the authoritative snapshot (history and totals), regardless of editing mode, using an iterative maximum. Benefit: stable table width when editing large scores, clearer separation of layout from rendering, and no unbounded spread of round cells into a function call. Regression: offsetting extreme scores then edit the first round; width/value preserved in Chromium.
- Improvement 2: `app.js`, `request`. Before: unconditional `response.json()` leaked a parsing error on a plain-text/HTML response. After: explicit JSON parsing error message includes HTTP status; only parsed API 404 results can trigger setup. Benefit: understandable feedback and retained unsaved inputs without treating a non-JSON 404 as absence of a game. Regressions: plain-text 502 during score entry, plain-text 404 at startup. Both passed in scripted Chromium checks.
- Added `src/test/java/com/dutchblitzscorer/web/LiveApplicationTest.java`: actual random-port Spring Boot integration test using JDK HttpClient and the configured ObjectMapper; tests static resources, JSON properties, REST statuses, completion/ties, earlier corrections, alias and renumbering. No new dependencies. Test supplied but not executed because Maven and Spring dependencies are missing.
- Existing Stage 2 Java sources and tests, Maven POM, HTML, CSS and SVG files retained unchanged. No domain refactor needed; original seven patterns remain intact. No additional functionality introduced.

### Verification results and limits

- All 23 core sources compiled with JDK 21 targeting Java 19 using `javac --release 19 -Xlint:all`. All 22 standalone scenarios passed. `node --check app.js` passed.
- `verification/stage3_browser_check.py`: all 18 browser checks passed (including all 21 normal screen-width/player-count combinations); 3 new regression checks for stable extreme-score editing and non-JSON responses. Offline actual assets plus scripted API responses, not a live server. Existing Stage 2 script and results retained for traceability. Updated phone screenshots from the Stage 3 run included.
- Total supplied JUnit tests: 36 (25 core, 10 MockMvc, 1 live server). No actual JUnit test execution or Spring Boot compilation/startup in this environment. `verification/STAGE3_RESULTS.txt` captures executed evidence. No verified executable JAR produced. Local gate: `mvn clean package`, confirm test reports and BUILD SUCCESS, run `java -jar target/DutchBlitzScorer-1.0.0.jar`, verify real UI and phone.
- Known tradeoffs: compact edit/delete targets for narrow phones, exceptionally wide scores scroll only within table, and long names truncate visually. One shared in-memory game is intended for one scorekeeper; stale concurrent client views are not coordinated. No authentication, public hosting, database or additional client coordination introduced.
