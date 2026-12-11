package com.dutchblitzscorer.domain.factory;

import com.dutchblitzscorer.domain.model.Card;
import com.dutchblitzscorer.domain.model.Game;
import com.dutchblitzscorer.domain.model.Player;
import java.util.ArrayList;
import java.util.List;

public final class DutchBlitzGameCreator extends GameCreator {
    @Override
    public Game createGame(List<String> names, List<Card> cards) {
        if (names == null || names.size() < 2 || names.size() > 4) {
            throw new IllegalArgumentException("Select two to four players.");
        }
        if (cards != null && cards.size() != names.size()) {
            throw new IllegalArgumentException("Select one card for each player.");
        }
        List<Player> players = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            // Legacy name-only API assigns distinct cards in enum order.
            Card card = cards == null ? Card.values()[i] : cards.get(i);
            players.add(new Player(i + 1, names.get(i), card));
        }
        return new Game(players);
    }
}
