package edu.project.cardgame.history;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Serializes I/O off the EDT; failed saves remain visible for this application session. */
public final class RunHistory implements AutoCloseable {
    private final RunHistoryStore store;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "run-history-io");
        thread.setDaemon(true);
        return thread;
    });
    // Accessed only by the worker.
    private final Map<UUID, RunSummary> session = new LinkedHashMap<>();
    private final Map<UUID, RunSummary> unsaved = new LinkedHashMap<>();

    public RunHistory(RunHistoryStore store) { this.store = Objects.requireNonNull(store, "store"); }

    public CompletableFuture<HistorySnapshot> record(RunSummary run) {
        Objects.requireNonNull(run, "run");
        return CompletableFuture.supplyAsync(() -> {
            session.putIfAbsent(run.id(), run);
            try {
                store.append(run);
                unsaved.remove(run.id());
            } catch (IOException | SecurityException failure) {
                unsaved.put(run.id(), run);
            }
            return read();
        }, worker);
    }

    public CompletableFuture<HistorySnapshot> snapshot() {
        return CompletableFuture.supplyAsync(this::read, worker);
    }

    private HistorySnapshot read() {
        var runs = new LinkedHashMap<UUID, RunSummary>();
        String status;
        try {
            HistorySnapshot loaded = store.load();
            loaded.runs().forEach(run -> runs.put(run.id(), run));
            status = loaded.status();
        } catch (IOException | SecurityException failure) {
            status = "History could not be read. Check the history file and its permissions.";
        }
        session.values().forEach(run -> runs.putIfAbsent(run.id(), run));
        if (!unsaved.isEmpty()) {
            status = unsaved.size() + " run(s) could not be saved and are visible only in this session. "
                    + "Check the history file and its permissions. " + status;
        }
        var sorted = new ArrayList<>(runs.values());
        sorted.sort(Comparator.comparing(RunSummary::completedAt).reversed());
        return new HistorySnapshot(sorted, status);
    }

    /** Called by Main on the game thread, never the EDT. Bound shutdown if storage stalls. */
    @Override public void close() {
        worker.shutdown();
        try {
            if (!worker.awaitTermination(2, TimeUnit.SECONDS)) {
                System.err.println("History storage did not finish before exit; the latest run may not be saved.");
                worker.shutdownNow();
            }
        } catch (InterruptedException interrupted) {
            worker.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
