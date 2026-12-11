package com.dutchblitzscorer.infrastructure;

import com.dutchblitzscorer.domain.GameStore;
import com.dutchblitzscorer.domain.model.Game;

/** Stores only the current game; all data disappears when the JVM stops. */
public final class InMemoryGameStore implements GameStore {
    private Game game;

    @Override
    public Game get() { return game; }

    @Override
    public void save(Game game) { this.game = game; }
}
