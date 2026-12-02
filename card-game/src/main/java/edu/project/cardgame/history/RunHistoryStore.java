package edu.project.cardgame.history;

import java.io.IOException;

/** Blocking storage contract. Call through RunHistory from interactive code. */
public interface RunHistoryStore {
    HistorySnapshot load() throws IOException;
    /** Append once per run ID; never replace existing records. */
    void append(RunSummary run) throws IOException;
}
