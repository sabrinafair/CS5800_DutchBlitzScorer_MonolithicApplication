package com.dutchblitzscorer.application;

/** A list of entries preserves duplicates for validation instead of overwriting them in a map. */
public record ScoreEntry(Integer playerId, Integer score) { }
