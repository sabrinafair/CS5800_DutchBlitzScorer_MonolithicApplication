package com.dutchblitzscorer.domain;

import com.dutchblitzscorer.domain.model.Game;

public interface GameStore {
    Game get();
    void save(Game game);
}
