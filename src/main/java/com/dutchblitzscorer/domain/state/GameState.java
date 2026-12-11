package com.dutchblitzscorer.domain.state;

import com.dutchblitzscorer.domain.model.GameStatus;

/** State pattern: encapsulates whether the current game permits another round. */
public interface GameState {
    void validateAdd();
    GameStatus status();
}
