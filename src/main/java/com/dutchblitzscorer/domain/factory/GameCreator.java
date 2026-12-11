package com.dutchblitzscorer.domain.factory;

import com.dutchblitzscorer.domain.model.Card;
import com.dutchblitzscorer.domain.model.Game;
import java.util.List;

/** Factory Method pattern: the facade delegates creation to a concrete creator,
 * keeping player setup and initial game construction in one place. */
public abstract class GameCreator {
    public Game createGame(List<String> names) {
        return createGame(names, null);
    }

    public abstract Game createGame(List<String> names, List<Card> cards);
}
