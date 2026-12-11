package com.dutchblitzscorer.domain.observer;

import com.dutchblitzscorer.domain.model.Game;
import com.dutchblitzscorer.domain.strategy.WinningStrategy;

public final class WinnerObserver implements GameObserver {
    private final WinningStrategy strategy;

    public WinnerObserver(WinningStrategy strategy) {
        this.strategy = strategy;
    }

    @Override
    public void onScoresChanged(Game game) {
        // Synchronous notification keeps the snapshot's status and winners current.
        game.setOutcome(strategy.findWinners(game.totals()));
    }
}
