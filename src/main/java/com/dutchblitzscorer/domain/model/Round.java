package com.dutchblitzscorer.domain.model;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** An immutable round: its scores cannot be modified after construction. */
public final class Round {
    private final int number;
    private final Map<Integer, Integer> scores;

    private Round(int number, Map<Integer, Integer> scores) {
        this.number = number;
        this.scores = Map.copyOf(scores);
    }

    public int getNumber() { return number; }
    public Map<Integer, Integer> getScores() { return scores; }

    // Only Game can renumber an existing immutable round after deletion.
    Round withNumber(int newNumber) {
        return new Round(newNumber, scores);
    }

    /** Builder pattern: incrementally validates one score per player and creates
     * a complete immutable Round, sharing construction between add and edit. */
    public static final class Builder {
        private final int number;
        private final Set<Integer> playerIds;
        private final Map<Integer, Integer> scores = new LinkedHashMap<>();

        public Builder(int number, Set<Integer> playerIds) {
            if (number < 1 || playerIds == null || playerIds.isEmpty()) {
                throw new IllegalArgumentException("A round requires a positive number and players.");
            }
            this.number = number;
            this.playerIds = Set.copyOf(playerIds);
        }

        public Builder addScore(Integer playerId, Integer score) {
            if (playerId == null || !playerIds.contains(playerId)) {
                throw new IllegalArgumentException("Unknown player ID: " + playerId);
            }
            if (score == null) {
                throw new IllegalArgumentException("Each player requires an integer score.");
            }
            if (scores.containsKey(playerId)) {
                throw new IllegalArgumentException("Duplicate score for player " + playerId);
            }
            scores.put(playerId, score);
            return this;
        }

        public Round build() {
            if (!scores.keySet().equals(playerIds)) {
                throw new IllegalArgumentException("Provide exactly one score for every player.");
            }
            return new Round(number, scores);
        }
    }
}
