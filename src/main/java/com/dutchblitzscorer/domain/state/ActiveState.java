package com.dutchblitzscorer.domain.state;

import com.dutchblitzscorer.domain.model.GameStatus;

public final class ActiveState implements GameState {
    @Override
    public void validateAdd() { /* An active game accepts new rounds. */ }

    @Override
    public GameStatus status() { return GameStatus.ACTIVE; }
}
