package com.dutchblitzscorer.domain.model;

import com.dutchblitzscorer.domain.observer.GameObserver;
import com.dutchblitzscorer.domain.state.ActiveState;
import com.dutchblitzscorer.domain.state.CompletedState;
import com.dutchblitzscorer.domain.state.GameState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;

public final class Game {
    private final List<Player> players;
    private final List<Round> rounds = new ArrayList<>();
    private final List<GameObserver> observers = new ArrayList<>();
    private GameState state = new ActiveState();
    private List<Integer> winnerIds = List.of();

    public Game(List<Player> players) {
        if (players == null || players.size() < 2 || players.size() > 4) {
            throw new IllegalArgumentException("A game requires two to four players.");
        }
        this.players = List.copyOf(players);
        if (playerIds().size() != players.size()
                || players.stream().map(Player::card).distinct().count() != players.size()) {
            throw new IllegalArgumentException("Player IDs and cards must be unique.");
        }
    }

    public List<Player> getPlayers() { return players; }
    public List<Round> getRounds() { return List.copyOf(rounds); }
    public GameStatus getStatus() { return state.status(); }
    public List<Integer> getWinnerIds() { return winnerIds; }

    public Set<Integer> playerIds() {
        return players.stream().map(Player::id).collect(Collectors.toUnmodifiableSet());
    }

    public int nextRoundNumber() { return rounds.size() + 1; }

    public int lastRoundNumber() {
        if (rounds.isEmpty()) {
            throw new IllegalStateException("No rounds have been recorded.");
        }
        return rounds.size();
    }

    public void validateRoundNumber(int number) {
        if (number < 1) {
            throw new IllegalArgumentException("Round number must be positive.");
        }
        if (number > lastRoundNumber()) {
            throw new NoSuchElementException("Round " + number + " does not exist.");
        }
    }

    public void addRound(Round round) {
        state.validateAdd(); // State pattern: no conditional status checks in the mutation.
        validateScores(round);
        if (round.getNumber() != nextRoundNumber()) {
            throw new IllegalArgumentException("Incorrect new round number.");
        }
        rounds.add(round);
        notifyObservers();
    }

    public void editRound(int number, Round replacement) {
        validateRoundNumber(number);
        validateScores(replacement);
        if (replacement.getNumber() != number) {
            throw new IllegalArgumentException("Replacement must keep its round number.");
        }
        rounds.set(number - 1, replacement);
        notifyObservers();
    }

    public void deleteRound(int number) {
        validateRoundNumber(number);
        rounds.remove(number - 1);
        // Preserve chronological order and consecutive display numbers.
        for (int i = number - 1; i < rounds.size(); i++) {
            rounds.set(i, rounds.get(i).withNumber(i + 1));
        }
        notifyObservers();
    }

    private void validateScores(Round round) {
        if (round == null || !round.getScores().keySet().equals(playerIds())) {
            throw new IllegalArgumentException("Round must contain exactly the current players.");
        }
    }

    // Round history is the sole source of scores; long totals prevent int overflow.
    public Map<Integer, Long> totals() {
        Map<Integer, Long> totals = new LinkedHashMap<>();
        for (Player player : players) {
            long sum = 0;
            for (Round round : rounds) {
                sum += round.getScores().get(player.id());
            }
            totals.put(player.id(), sum);
        }
        return totals;
    }

    public void setOutcome(List<Integer> winnerIds) {
        this.winnerIds = List.copyOf(winnerIds);
        state = winnerIds.isEmpty() ? new ActiveState() : new CompletedState();
    }

    public void registerObserver(GameObserver observer) {
        observers.add(observer);
    }

    private void notifyObservers() {
        for (GameObserver observer : observers) {
            observer.onScoresChanged(this);
        }
    }
}
