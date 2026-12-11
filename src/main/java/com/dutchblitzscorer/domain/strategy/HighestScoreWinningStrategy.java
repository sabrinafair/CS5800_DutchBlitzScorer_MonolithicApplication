package com.dutchblitzscorer.domain.strategy;

import java.util.List;
import java.util.Map;

public final class HighestScoreWinningStrategy implements WinningStrategy {
    public static final int WINNING_SCORE = 75;

    @Override
    public List<Integer> findWinners(Map<Integer, Long> totals) {
        long highest = totals.values().stream().mapToLong(Long::longValue).max().orElse(0);
        if (highest < WINNING_SCORE) {
            return List.of();
        }
        return totals.entrySet().stream()
                .filter(entry -> entry.getValue() == highest)
                .map(Map.Entry::getKey)
                .toList();
    }
}
