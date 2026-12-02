package edu.project.cardgame.history;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.Channels;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.UUID;

/** Versioned UTF-8 rows. Append-only so damaged rows never erase valid history. */
public final class FileRunHistoryStore implements RunHistoryStore {
    private final Path file;

    public FileRunHistoryStore(Path file) {
        this.file = Objects.requireNonNull(file, "file").toAbsolutePath();
    }

    public static Path defaultPath() {
        return Path.of(System.getProperty("user.home"), ".javadungeon", "run-history.tsv");
    }

    @Override public HistorySnapshot load() throws IOException {
        try (var reader = new BufferedReader(new InputStreamReader(Files.newInputStream(file), StandardCharsets.UTF_8))) {
            return parse(reader);
        } catch (NoSuchFileException missing) {
            return new HistorySnapshot(java.util.List.of(), "No completed runs yet.");
        }
    }

    private static HistorySnapshot parse(BufferedReader reader) throws IOException {
        var runs = new LinkedHashMap<UUID, RunSummary>();
        int skipped = 0;
        // The decoder replaces invalid UTF-8 within a row; that row then fails validation.
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isBlank()) { continue; }
            try {
                String[] fields = line.split("\t", -1);
                if (fields.length != 7 || !fields[0].equals("1")) {
                    throw new IllegalArgumentException("Unsupported row");
                }
                RunSummary run = new RunSummary(UUID.fromString(fields[1]), Instant.parse(fields[2]),
                        RunSummary.Outcome.valueOf(fields[3]), Integer.parseInt(fields[4]),
                        Integer.parseInt(fields[5]), Integer.parseInt(fields[6]));
                runs.putIfAbsent(run.id(), run);
            } catch (IllegalArgumentException | java.time.DateTimeException malformed) {
                skipped++;
            }
        }
        return new HistorySnapshot(new ArrayList<>(runs.values()), skipped == 0 ? ""
                : "Ignored " + skipped + " malformed or unsupported history row(s); original file preserved.");
    }

    @Override public void append(RunSummary run) throws IOException {
        Files.createDirectories(file.getParent());
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE);
             var reader = new BufferedReader(new InputStreamReader(Channels.newInputStream(channel), StandardCharsets.UTF_8));
             FileLock lock = channel.tryLock()) {
            if (lock == null) { throw new IOException("History is in use by another game."); }
            // Read through the locked handle: Windows rejects reads through a second handle.
            if (parse(reader).runs().stream().anyMatch(saved -> saved.id().equals(run.id()))) { return; }
            // A leading newline separates our record from a truncated final row after a crash.
            String row = "\n1\t" + run.id() + "\t" + run.completedAt() + "\t" + run.outcome()
                    + "\t" + run.roomsCleared() + "\t" + run.remainingHp() + "\t" + run.deckSize() + "\n";
            ByteBuffer bytes = StandardCharsets.UTF_8.encode(row);
            channel.position(channel.size());
            while (bytes.hasRemaining()) { channel.write(bytes); }
            channel.force(true);
        } catch (OverlappingFileLockException busy) {
            throw new IOException("History is in use by another game.", busy);
        }
    }
}
