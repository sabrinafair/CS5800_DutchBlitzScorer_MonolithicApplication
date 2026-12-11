package com.dutchblitzscorer.domain;

import com.dutchblitzscorer.domain.factory.DutchBlitzGameCreator;
import com.dutchblitzscorer.domain.model.Game;
import com.dutchblitzscorer.domain.model.Round;
import com.dutchblitzscorer.domain.observer.WinnerObserver;
import com.dutchblitzscorer.domain.strategy.HighestScoreWinningStrategy;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class DesignPatternsTest {
    @Test
    void builderRejectsMissingDuplicateAndUnknownScores() {
        Round.Builder builder = new Round.Builder(1, Set.of(1, 2));
        builder.addScore(1, 5);
        assertThrows(IllegalArgumentException.class, builder::build);
        assertThrows(IllegalArgumentException.class, () -> builder.addScore(1, 3));
        assertThrows(IllegalArgumentException.class, () -> builder.addScore(3, 3));
        Round round = builder.addScore(2, -1).build();
        assertEquals(Map.of(1, 5, 2, -1), round.getScores());
    }

    @Test
    void strategyHandlesBelowThresholdAndHighestTies() {
        HighestScoreWinningStrategy strategy = new HighestScoreWinningStrategy();
        assertTrue(strategy.findWinners(Map.of(1, 74L, 2, 74L)).isEmpty());
        assertEquals(Set.of(1, 2), Set.copyOf(strategy.findWinners(Map.of(1, 80L, 2, 80L, 3, 75L))));
    }

    @Test
    void observersAreNotifiedOnlyAfterSuccessfulMutations() {
        Game game = new DutchBlitzGameCreator().createGame(List.of("A", "B"));
        AtomicInteger calls = new AtomicInteger();
        game.registerObserver(new WinnerObserver(new HighestScoreWinningStrategy()));
        game.registerObserver(changed -> calls.incrementAndGet());
        Round round = new Round.Builder(1, game.playerIds()).addScore(1, 80).addScore(2, 0).build();
        game.addRound(round);
        assertEquals(1, calls.get());
        assertThrows(IllegalStateException.class, () -> game.addRound(round));
        assertThrows(IllegalArgumentException.class, () -> game.deleteRound(0));
        assertEquals(1, calls.get());
        game.editRound(1, new Round.Builder(1, game.playerIds()).addScore(1, 10).addScore(2, 0).build());
        assertEquals(2, calls.get());
        game.deleteRound(1);
        assertEquals(3, calls.get());
    }
}
