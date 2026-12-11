package com.dutchblitzscorer.domain.command;

import com.dutchblitzscorer.domain.model.Game;
import com.dutchblitzscorer.domain.model.Round;

public record AddRoundCommand(Game game, Round round) implements GameCommand {
    @Override
    public void execute() { game.addRound(round); }
}
