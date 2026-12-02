package edu.project.cardgame.history;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** An immutable completed run, not a resumable game state. */
public record RunSummary(UUID id, Instant completedAt, Outcome outcome,
                         int roomsCleared, int remainingHp, int deckSize) {
    public enum Outcome { VICTORY, DEFEAT }

    public RunSummary {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(completedAt, "completedAt");
        Objects.requireNonNull(outcome, "outcome");
        if (roomsCleared < 0 || remainingHp < 0 || deckSize < 0
                || (outcome == Outcome.DEFEAT && remainingHp != 0)
                || (outcome == Outcome.VICTORY && (remainingHp == 0 || roomsCleared == 0))) {
            throw new IllegalArgumentException("Invalid completed-run statistics.");
        }
    }
}
