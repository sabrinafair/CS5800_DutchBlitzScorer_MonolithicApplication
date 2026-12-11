package com.dutchblitzscorer.domain.strategy;

import java.util.List;
import java.util.Map;

/** Strategy pattern: isolates winner selection from round and game management. */
public interface WinningStrategy {
    List<Integer> findWinners(Map<Integer, Long> totals);
}
