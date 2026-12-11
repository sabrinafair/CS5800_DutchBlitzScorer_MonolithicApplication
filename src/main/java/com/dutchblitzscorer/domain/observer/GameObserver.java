package com.dutchblitzscorer.domain.observer;

import com.dutchblitzscorer.domain.model.Game;

/** Observer pattern: reacts to successful score changes without mixing rules into mutations. */
public interface GameObserver {
    void onScoresChanged(Game game);
}
