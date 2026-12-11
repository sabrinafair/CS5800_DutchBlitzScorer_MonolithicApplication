package com.dutchblitzscorer.domain.command;

import com.dutchblitzscorer.domain.model.Game;
import com.dutchblitzscorer.domain.model.Round;

public record EditRoundCommand(Game game, int roundNumber, Round replacement) implements GameCommand {
    @Override
    public void execute() { game.editRound(roundNumber, replacement); }
}
