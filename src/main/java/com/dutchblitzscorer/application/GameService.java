package com.dutchblitzscorer.application;

import com.dutchblitzscorer.domain.GameStore;
import com.dutchblitzscorer.domain.command.AddRoundCommand;
import com.dutchblitzscorer.domain.command.DeleteRoundCommand;
import com.dutchblitzscorer.domain.command.EditRoundCommand;
import com.dutchblitzscorer.domain.command.GameCommand;
import com.dutchblitzscorer.domain.factory.GameCreator;
import com.dutchblitzscorer.domain.model.Card;
import com.dutchblitzscorer.domain.model.Game;
import com.dutchblitzscorer.domain.model.Round;
import com.dutchblitzscorer.domain.observer.WinnerObserver;
import com.dutchblitzscorer.domain.strategy.WinningStrategy;
import java.util.List;
import java.util.NoSuchElementException;

/** Facade pattern: exposes simple use-case methods and hides factory, store,
 * builder, commands and observer setup from the controller. */
public final class GameService {
    private final GameCreator creator;
    private final GameStore store;
    private final WinningStrategy strategy;

    public GameService(GameCreator creator, GameStore store, WinningStrategy strategy) {
        this.creator = creator;
        this.store = store;
        this.strategy = strategy;
    }

    // Synchronize whole use cases so concurrent HTTP requests cannot interleave
    // validation, history mutation and snapshot creation on the single game.
    public synchronized GameSnapshot startGame(List<String> names) {
        return startGame(names, null);
    }

    public synchronized GameSnapshot startGame(List<String> names, List<Card> cards) {
        Game game = creator.createGame(names, cards);
        game.registerObserver(new WinnerObserver(strategy));
        store.save(game); // Replace the old game only after successful construction.
        return GameSnapshot.from(game);
    }

    public synchronized GameSnapshot getGame() {
        return GameSnapshot.from(requireGame());
    }

    public synchronized GameSnapshot addRound(List<ScoreEntry> scores) {
        Game game = requireGame();
        Round round = buildRound(game, game.nextRoundNumber(), scores);
        return execute(game, new AddRoundCommand(game, round));
    }

    public synchronized GameSnapshot editRound(int number, List<ScoreEntry> scores) {
        Game game = requireGame();
        game.validateRoundNumber(number);
        Round round = buildRound(game, number, scores);
        return execute(game, new EditRoundCommand(game, number, round));
    }

    public synchronized GameSnapshot deleteRound(int number) {
        Game game = requireGame();
        return execute(game, new DeleteRoundCommand(game, number));
    }

    // Preserve the original last-round use cases as thin compatibility aliases.
    public synchronized GameSnapshot editLastRound(List<ScoreEntry> scores) {
        return editRound(requireGame().lastRoundNumber(), scores);
    }

    public synchronized GameSnapshot deleteLastRound() {
        return deleteRound(requireGame().lastRoundNumber());
    }

    private Game requireGame() {
        Game game = store.get();
        if (game == null) {
            throw new NoSuchElementException("No game exists. Start a new game first.");
        }
        return game;
    }

    private Round buildRound(Game game, int number, List<ScoreEntry> scores) {
        if (scores == null) {
            throw new IllegalArgumentException("Round scores are required.");
        }
        Round.Builder builder = new Round.Builder(number, game.playerIds());
        for (ScoreEntry entry : scores) {
            if (entry == null) {
                throw new IllegalArgumentException("Score entries cannot be null.");
            }
            builder.addScore(entry.playerId(), entry.score());
        }
        return builder.build();
    }

    private GameSnapshot execute(Game game, GameCommand command) {
        command.execute();
        return GameSnapshot.from(game);
    }
}
