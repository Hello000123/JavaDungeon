package edu.project.cardgame.history;

import java.util.List;

/** Safe to pass from the history worker to the EDT. */
public record HistorySnapshot(List<RunSummary> runs, String status) {
    public HistorySnapshot { runs = List.copyOf(runs); }
}
