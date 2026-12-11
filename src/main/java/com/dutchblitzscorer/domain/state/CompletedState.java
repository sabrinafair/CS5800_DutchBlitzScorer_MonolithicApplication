package com.dutchblitzscorer.domain.state;

import com.dutchblitzscorer.domain.model.GameStatus;

public final class CompletedState implements GameState {
    @Override
    public void validateAdd() {
        throw new IllegalStateException("Game is completed. Correct a round or start a new game.");
    }

    @Override
    public GameStatus status() { return GameStatus.COMPLETED; }
}
