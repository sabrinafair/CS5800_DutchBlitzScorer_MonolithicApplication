package com.dutchblitzscorer.application;

import com.dutchblitzscorer.domain.factory.DutchBlitzGameCreator;
import com.dutchblitzscorer.domain.model.Card;
import com.dutchblitzscorer.domain.model.GameStatus;
import com.dutchblitzscorer.domain.model.Player;
import com.dutchblitzscorer.domain.model.Round;
import com.dutchblitzscorer.domain.strategy.HighestScoreWinningStrategy;
import com.dutchblitzscorer.infrastructure.InMemoryGameStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class GameServiceTest {
    private GameService service;

    @BeforeEach
    void setUp() {
        service = new GameService(new DutchBlitzGameCreator(), new InMemoryGameStore(),
                new HighestScoreWinningStrategy());
    }

    private GameSnapshot start() {
        return service.startGame(List.of("Alice", "Ben", "Cara"));
    }

    private List<ScoreEntry> scores(int... values) {
        return IntStream.range(0, values.length)
                .mapToObj(i -> new ScoreEntry(i + 1, values[i])).toList();
    }

    @Test
    void ac01ValidGameStartsAtZero() {
        GameSnapshot game = start();
        assertEquals(List.of("Alice", "Ben", "Cara"), game.players().stream().map(Player::name).toList());
        assertEquals(Map.of(1, 0L, 2, 0L, 3, 0L), game.totals());
        assertEquals(GameStatus.ACTIVE, game.status());
        assertTrue(game.rounds().isEmpty());
        assertTrue(game.winnerIds().isEmpty());
    }

    @Test
    void ac02InvalidSetupPreservesExistingGame() {
        start();
        GameSnapshot before = service.addRound(scores(10, 0, 5));
        for (List<String> names : List.of(List.of("A"), List.of("A", "B", "C", "D", "E"),
                List.of("A", "  "), List.<String>of())) {
            assertThrows(IllegalArgumentException.class, () -> service.startGame(names));
            assertEquals(before, service.getGame());
        }
        assertThrows(IllegalArgumentException.class, () -> service.startGame(Arrays.asList("A", null)));
        assertThrows(IllegalArgumentException.class, () -> service.startGame(null));
        assertEquals(before, service.getGame());
    }

    @Test
    void ac03SignedScoresIncludingZero() {
        start();
        GameSnapshot game = service.addRound(scores(15, -4, 0));
        assertEquals(Map.of(1, 15L, 2, -4L, 3, 0L), game.totals());
        assertEquals(Map.of(1, 15, 2, -4, 3, 0), game.rounds().get(0).getScores());
    }

    @Test
    void ac04TotalsAccumulate() {
        start();
        service.addRound(scores(20, 0, 0));
        assertEquals(35L, service.addRound(scores(15, 0, 0)).totals().get(1));
    }

    @Test
    void ac05SnapshotContainsNamesHistoryAndTotals() {
        start();
        service.addRound(scores(20, -4, 10));
        service.addRound(scores(15, 4, -1));
        GameSnapshot game = service.getGame();
        assertEquals(List.of("Alice", "Ben", "Cara"), game.players().stream().map(Player::name).toList());
        assertEquals(List.of(1, 2), game.rounds().stream().map(Round::getNumber).toList());
        assertEquals(Map.of(1, 20, 2, -4, 3, 10), game.rounds().get(0).getScores());
        assertEquals(Map.of(1, 15, 2, 4, 3, -1), game.rounds().get(1).getScores());
        assertEquals(Map.of(1, 35L, 2, 0L, 3, 9L), game.totals());
        // Visual rendering will be verified in Stages 2 and 3.
    }

    @Test
    void ac06EditLastRoundRetainsNumber() {
        start();
        service.addRound(scores(20, 0, 0));
        service.addRound(scores(15, 0, 0));
        GameSnapshot game = service.editLastRound(scores(10, 0, 0));
        assertEquals(30L, game.totals().get(1));
        assertEquals(2, game.rounds().get(1).getNumber());
        assertEquals(10, game.rounds().get(1).getScores().get(1));
    }

    @Test
    void ac07DeleteLastRound() {
        start();
        service.addRound(scores(20, 0, 0));
        service.addRound(scores(10, 0, 0));
        GameSnapshot game = service.deleteLastRound();
        assertEquals(20L, game.totals().get(1));
        assertEquals(1, game.rounds().size());
    }

    @Test
    void ac08EmptyHistoryCannotBeCorrected() {
        GameSnapshot before = start();
        assertThrows(IllegalStateException.class, () -> service.editLastRound(scores(1, 2, 3)));
        assertThrows(IllegalStateException.class, service::deleteLastRound);
        assertThrows(IllegalStateException.class, () -> service.editRound(1, scores(1, 2, 3)));
        assertThrows(IllegalStateException.class, () -> service.deleteRound(1));
        assertEquals(before, service.getGame());
    }

    @Test
    void ac09HighestScoreWinsRatherThanEveryQualifyingPlayer() {
        start();
        service.addRound(scores(70, 69, 10));
        GameSnapshot game = service.addRound(scores(10, 7, 0));
        assertEquals(GameStatus.COMPLETED, game.status());
        assertEquals(List.of(1), game.winnerIds());
    }

    @Test
    void ac10TiedPlayersWinAtExactly75() {
        start();
        GameSnapshot game = service.addRound(scores(75, 75, 74));
        assertEquals(List.of(1, 2), game.winnerIds());
        assertEquals(GameStatus.COMPLETED, game.status());
    }

    @Test
    void ac11CompletedGameRejectsNewRound() {
        start();
        GameSnapshot before = service.addRound(scores(75, 0, 0));
        assertThrows(IllegalStateException.class, () -> service.addRound(scores(1, 2, 3)));
        assertEquals(before, service.getGame());
    }

    @Test
    void ac12EditAndDeleteCanReactivateCompletedGame() {
        start();
        service.addRound(scores(70, 0, 0));
        service.addRound(scores(10, 0, 0));
        GameSnapshot edited = service.editLastRound(scores(4, 0, 0));
        assertEquals(GameStatus.ACTIVE, edited.status());
        assertTrue(edited.winnerIds().isEmpty());
        service.addRound(scores(2, 0, 0));
        GameSnapshot deleted = service.deleteLastRound();
        assertEquals(GameStatus.ACTIVE, deleted.status());
        assertTrue(deleted.winnerIds().isEmpty());
    }

    @Test
    void ac13ValidNewGameReplacesOldGame() {
        start();
        service.addRound(scores(75, 0, 0));
        GameSnapshot game = service.startGame(List.of("New A", "New B"));
        assertEquals(Map.of(1, 0L, 2, 0L), game.totals());
        assertTrue(game.rounds().isEmpty());
        assertEquals(GameStatus.ACTIVE, game.status());
    }

    @Test
    void ac14InvalidScoresDoNotChangeHistory() {
        start();
        GameSnapshot before = service.addRound(scores(5, -1, 0));
        List<List<ScoreEntry>> invalid = List.of(scores(1, 2), scores(1, 2, 3, 4),
                List.of(new ScoreEntry(1, 1), new ScoreEntry(1, 2), new ScoreEntry(3, 3)),
                List.of(new ScoreEntry(1, 1), new ScoreEntry(2, 2), new ScoreEntry(99, 3)),
                List.of(new ScoreEntry(1, null), new ScoreEntry(2, 2), new ScoreEntry(3, 3)),
                List.of(new ScoreEntry(null, 1), new ScoreEntry(2, 2), new ScoreEntry(3, 3)),
                Arrays.asList(new ScoreEntry(1, 1), null, new ScoreEntry(3, 3)));
        for (List<ScoreEntry> entries : invalid) {
            assertThrows(IllegalArgumentException.class, () -> service.addRound(entries));
            assertThrows(IllegalArgumentException.class, () -> service.editLastRound(entries));
            assertEquals(before, service.getGame());
        }
        assertThrows(IllegalArgumentException.class, () -> service.addRound(null));
        assertThrows(IllegalArgumentException.class, () -> service.editRound(1, null));
        assertEquals(before, service.getGame());
        // Non-integer JSON values must be rejected at the REST boundary in Stage 2.
    }

    @Test
    void editAndDeleteEarlierRoundsPreserveOrderAndRenumber() {
        start();
        service.addRound(scores(10, 2, 0));
        service.addRound(scores(20, 3, 0));
        service.addRound(scores(30, 4, 0));
        GameSnapshot edited = service.editRound(1, scores(5, 2, 0));
        assertEquals(55L, edited.totals().get(1));
        assertEquals(20, edited.rounds().get(1).getScores().get(1));
        GameSnapshot deleted = service.deleteRound(2);
        assertEquals(35L, deleted.totals().get(1));
        assertEquals(List.of(1, 2), deleted.rounds().stream().map(Round::getNumber).toList());
        assertEquals(30, deleted.rounds().get(1).getScores().get(1));
        assertEquals(3, service.addRound(scores(1, 1, 1)).rounds().get(2).getNumber());
    }

    @Test
    void earlierCorrectionsChangeWinnersAndReopenGame() {
        start();
        service.addRound(scores(50, 50, 0));
        service.addRound(scores(30, 26, 0));
        assertEquals(List.of(1), service.getGame().winnerIds());
        assertEquals(List.of(1, 2), service.editRound(1, scores(46, 50, 0)).winnerIds());
        assertEquals(List.of(2), service.editRound(1, scores(40, 50, 0)).winnerIds());
        GameSnapshot game = service.deleteRound(1);
        assertEquals(GameStatus.ACTIVE, game.status());
        assertTrue(game.winnerIds().isEmpty());
    }

    @Test
    void invalidRoundTargetsLeaveHistoryUnchanged() {
        start();
        GameSnapshot before = service.addRound(scores(5, 0, 0));
        assertThrows(NoSuchElementException.class, () -> service.editRound(2, scores(1, 2, 3)));
        assertThrows(NoSuchElementException.class, () -> service.deleteRound(2));
        assertThrows(IllegalArgumentException.class, () -> service.editRound(0, scores(1, 2, 3)));
        assertThrows(IllegalArgumentException.class, () -> service.deleteRound(-1));
        assertEquals(before, service.getGame());
    }

    @Test
    void explicitCardsAreUniqueAndNamesMayRepeat() {
        GameSnapshot game = service.startGame(List.of("Same", "Same"),
                List.of(Card.RED_BUGGY, Card.YELLOW_BUCKET));
        assertEquals(List.of(1, 2), game.players().stream().map(Player::id).toList());
        assertEquals(List.of(Card.RED_BUGGY, Card.YELLOW_BUCKET), game.players().stream().map(Player::card).toList());
        assertThrows(IllegalArgumentException.class, () -> service.startGame(List.of("A", "B"),
                List.of(Card.BLUE_PLOW, Card.BLUE_PLOW)));
        assertThrows(IllegalArgumentException.class, () -> service.startGame(List.of("A", "B"),
                List.of(Card.BLUE_PLOW)));
        assertThrows(IllegalArgumentException.class, () -> service.startGame(List.of("A", "B"),
                Arrays.asList(Card.BLUE_PLOW, null)));
        assertEquals(game, service.getGame());
    }

    @Test
    void defaultCardsAreDistinctForFourPlayers() {
        GameSnapshot game = service.startGame(List.of("A", "B", "C", "D"));
        assertEquals(List.of(Card.values()), game.players().stream().map(Player::card).toList());
    }

    @Test
    void missingGameOperationsFail() {
        assertThrows(NoSuchElementException.class, service::getGame);
        assertThrows(NoSuchElementException.class, () -> service.addRound(scores(1, 2)));
        assertThrows(NoSuchElementException.class, () -> service.editRound(1, scores(1, 2)));
        assertThrows(NoSuchElementException.class, () -> service.deleteRound(1));
    }

    @Test
    void snapshotsAreImmutableAndNotLiveViews() {
        GameSnapshot before = start();
        GameSnapshot first = service.addRound(scores(1, 2, 3));
        assertThrows(UnsupportedOperationException.class, () -> first.rounds().get(0).getScores().put(1, 9));
        assertThrows(UnsupportedOperationException.class, () -> first.totals().put(1, 9L));
        assertThrows(UnsupportedOperationException.class, () -> first.rounds().clear());
        assertThrows(UnsupportedOperationException.class, () -> first.players().clear());
        service.editRound(1, scores(4, 5, 6));
        assertTrue(before.rounds().isEmpty());
        assertEquals(1L, first.totals().get(1));
        assertEquals(1, first.rounds().get(0).getScores().get(1));
    }

    @Test
    void extremeSignedScoresDoNotOverflowIntegerTotals() {
        start();
        service.addRound(scores(Integer.MIN_VALUE, 0, 0));
        GameSnapshot game = service.addRound(scores(Integer.MIN_VALUE, 0, 0));
        assertEquals(-4294967296L, game.totals().get(1));
        assertEquals(GameStatus.ACTIVE, game.status());
    }
}
