package com.dutchblitzscorer.domain.model;

public record Player(int id, String name, Card card) {
    public Player {
        if (id <= 0 || name == null || name.isBlank() || card == null) {
            throw new IllegalArgumentException("Player requires a positive ID, nonblank name and card.");
        }
        name = name.strip();
    }
}
