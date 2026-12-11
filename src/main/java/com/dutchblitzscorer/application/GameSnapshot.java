package com.dutchblitzscorer.application;

import com.dutchblitzscorer.domain.model.Game;
import com.dutchblitzscorer.domain.model.GameStatus;
import com.dutchblitzscorer.domain.model.Player;
import com.dutchblitzscorer.domain.model.Round;
import java.util.List;
import java.util.Map;

/** Read-only DTO; never exposes mutable Game state to the web layer. */
public record GameSnapshot(List<Player> players, List<Round> rounds,
                           Map<Integer, Long> totals, GameStatus status, List<Integer> winnerIds) {
    public GameSnapshot {
        players = List.copyOf(players);
        rounds = List.copyOf(rounds);
        totals = Map.copyOf(totals);
        winnerIds = List.copyOf(winnerIds);
    }

    public static GameSnapshot from(Game game) {
        return new GameSnapshot(game.getPlayers(), game.getRounds(), game.totals(),
                game.getStatus(), game.getWinnerIds());
    }
}
