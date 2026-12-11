# Final review and acceptance traceability

Source baseline: `cs5800_monolith_dutchblitzscorer.docx` and subsequent approved UI/any-round changes. All seven required design patterns remain in place. The revised PlantUML sources in this folder are textual diagrams (not rendered or validated with PlantUML). They are a compact conceptual view, not an exhaustive reflection of every helper/accessor.

## Specification reconciliation

- UC-1: two to four players, nonblank names, distinct selected cards, stable IDs. Legacy name-only API assigns default distinct cards. Replacement occurs after successful validation.
- UC-2: one signed 32-bit integer per player. No new round after completion.
- UC-3: read-only snapshot, all scores and derived totals, status and winners. UI displays zero totals and a blank crown row before the first round. Subsequent crowns indicate highest total, including ties.
- UC-4 / UC-5: edit/delete **any** round, including after completion. Edit retains the round number; delete renumbers remaining rounds. Numbered PUT/DELETE routes extend the original `/last` routes, which still work. Invalid requests preserve history.
- UC-6: highest total at least 75 wins, ties share the win; correction reevaluates status and can reopen the game.
- Class changes: `Player.card`, `Card`, `GameStatus`, `ScoreEntry`; numbered round operations on facade, game and commands; `Map<Integer, Long>` for totals. `GameSnapshot` is an immutable DTO. Original component boundaries and one-JAR architecture unchanged.
- UI: Minimal Cream, Four-Card Accent title, transparent minimal line-art SVGs, narrow crown row above names, fixed table layout, long names visually truncated, no stacking. Exceptionally wide scores use table-only scroll.

## Acceptance criteria

Each row has supplied JUnit coverage; Maven execution is pending. The standalone Java and scripted Chromium checks below were actually executed. Mock browser responses are not evidence of live HTTP integration.

| ID | Core verification (executed) | Supplied REST test method (not executed) | Browser evidence (scripted API) |
|---|---|---|---|
| AC-1 | Valid setup | createsAndDisplaysZeroScoresWithCards | Setup, zero totals |
| AC-2 | Invalid setup atomicity | invalidStartPreservesExistingGame | Required name/card inputs; unique selection |
| AC-3 | Signed scores | signedScoresAndHistoryAreSerialized | Signed score entry |
| AC-4 | Accumulation | signedScoresAndHistoryAreSerialized | Totals display |
| AC-5 | Snapshot data | signedScoresAndHistoryAreSerialized | Round history, names, totals, responsive layout |
| AC-6 | Edit latest and earlier | lastRoundAliasesStillWork; editAndDeleteAnyRoundRenumbersHistory | Earlier-round edit |
| AC-7 | Delete latest and earlier | lastRoundAliasesStillWork; editAndDeleteAnyRoundRenumbersHistory | Earlier deletion and renumbering |
| AC-8 | Empty history rejection | emptyAndUnknownRoundErrors | Empty history display; no correction buttons |
| AC-9 | Highest wins | winnersAndCorrectionsAfterCompletion | Winner display |
| AC-10 | Tied winners | winnersAndCorrectionsAfterCompletion | Tied crowns/winner display |
| AC-11 | Completed add rejected | winnersAndCorrectionsAfterCompletion | Add hidden after completion |
| AC-12 | Edit/delete reopen | winnersAndCorrectionsAfterCompletion | Reopened after correction |
| AC-13 | Replace game | validNewGameReplacesPreviousGameWithDefaultCards | New-game setup and cancel |
| AC-14 | Invalid typed entries | badScoreTypesAndIdsDoNotMutateGame | Fractional score rejected; server error preserves entries |

Additional live server test: `LiveApplicationTest.staticAssetsAndGameLifecycleThroughActualHttpServer` starts the actual Spring Boot app on a random port, checks all static resources, HTTP status codes, JSON parser settings, winners, corrections and aliases. Supplied but not run here.

## Final local verification gate

1. Open this project with JDK 19 and Maven installed. Run `mvn clean package` (runs all 36 JUnit methods and creates the executable JAR if successful).
2. Confirm Maven reports zero failures/errors and `BUILD SUCCESS`. Check `target/surefire-reports/`.
3. Run `java -jar target/DutchBlitzScorer-1.0.0.jar`. Open `http://localhost:8080/` and check setup, add/edit/delete, winner and reopening, reload, and restart clearing game.
4. For physical-phone testing on a trusted local network, use the host computer's LAN IP and port 8080 if the firewall allows it. No authentication is implemented; do not expose it publicly. Check tap targets and keyboard behavior.
5. Do not report a successful JAR build or full JUnit pass until those commands actually succeed.

## Known limits

Maven and required dependency jars are unavailable here; Maven Central DNS failed. The Spring Boot code and JUnit suite remain uncompiled/unexecuted in this environment. No executable Spring Boot JAR is included. Java core compiled targeting release 19 using JDK 21. Browser checks used Chromium with scripted API responses, not live HTTP or a physical phone. Compact phone edit/delete controls are a tradeoff for keeping all columns visible. The single shared game is intended for one scorekeeper; stale concurrent browser views can target a different round after renumbering or new-game replacement. No multi-client coordination or additional functionality was added.
