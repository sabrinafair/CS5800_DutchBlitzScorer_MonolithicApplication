package com.dutchblitzscorer.domain.command;

import com.dutchblitzscorer.domain.model.Game;

public record DeleteRoundCommand(Game game, int roundNumber) implements GameCommand {
    @Override
    public void execute() { game.deleteRound(roundNumber); }
}
