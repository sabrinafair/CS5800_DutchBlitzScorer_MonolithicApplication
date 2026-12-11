package com.dutchblitzscorer.domain.command;

/** Command pattern: each round operation is an executable object, so the facade
 * uses the same invocation mechanism for add, edit and delete without an undo stack. */
public interface GameCommand {
    void execute();
}
