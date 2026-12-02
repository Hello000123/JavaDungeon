package edu.project.cardgame;

import edu.project.cardgame.app.GameController;
import edu.project.cardgame.card.Card;
import edu.project.cardgame.character.Enemy;
import edu.project.cardgame.character.Player;
import edu.project.cardgame.combat.BattleResult;
import edu.project.cardgame.history.*;
import edu.project.cardgame.ui.ConsoleView;
import edu.project.cardgame.ui.GameView;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Scanner;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;

public final class RunHistoryTests {
    private RunHistoryTests() { }
    private static int passed;

    public static int runAll() throws Exception {
        test("History round trips multiple runs across store instances and deduplicates IDs", RunHistoryTests::roundTrip);
        test("Missing history is empty and reading creates no file", RunHistoryTests::missing);
        test("Corrupt, truncated, unsupported and invalid UTF-8 rows preserve valid records", RunHistoryTests::corrupt);
        test("Unwritable history keeps the completed run in this session", RunHistoryTests::unwritable);
        test("Read failures are recoverable and preserve session results", RunHistoryTests::readFailure);
        test("Busy history fails promptly without changing existing bytes", RunHistoryTests::locked);
        test("History I/O is asynchronous and never uses the EDT", RunHistoryTests::background);
        test("Victory persists exactly one summary including chest, rest and boss", () -> completion(false));
        test("Defeat excludes the failed room and retains owned deck size", () -> completion(true));
        test("First-room defeat records zero cleared rooms", RunHistoryTests::initialDefeat);
        test("Battle, reward, route, chest and rest quits produce no history", RunHistoryTests::quits);
        test("Console history displays summary fields and recovery notices", RunHistoryTests::console);
        return passed;
    }

    private static RunSummary run(int seconds) {
        return new RunSummary(UUID.randomUUID(), Instant.parse("2026-12-03T02:03:04Z").plusSeconds(seconds),
                RunSummary.Outcome.VICTORY, 4, 22, 13);
    }

    private static void roundTrip() throws Exception {
        withFile(file -> {
            RunSummary first = run(0), second = run(1);
            FileRunHistoryStore store = new FileRunHistoryStore(file);
            store.append(first); store.append(second); store.append(first);
            check(new FileRunHistoryStore(file).load().runs().equals(List.of(first, second)), "All fields persist once");
            try (RunHistory history = new RunHistory(new FileRunHistoryStore(file))) {
                check(history.snapshot().get(3, TimeUnit.SECONDS).runs().equals(List.of(second, first)), "Newest first");
            }
            check(file.isAbsolute() && FileRunHistoryStore.defaultPath().isAbsolute(), "Stable absolute location");
        });
    }

    private static void missing() throws Exception {
        withFile(file -> {
            check(new FileRunHistoryStore(file).load().runs().isEmpty(), "Missing means empty");
            check(!Files.exists(file), "Read does not create history");
        });
    }

    private static void corrupt() throws Exception {
        withFile(file -> {
            FileRunHistoryStore store = new FileRunHistoryStore(file);
            RunSummary first = run(0), second = run(2);
            store.append(first);
            String valid = Files.readString(file, StandardCharsets.UTF_8);
            Files.writeString(file, valid + valid + "broken\n2\tunknown version\n"
                    + valid.replace("\t4\t22\t13", "\t-1\t22\t13")
                    + "1\ttruncated", StandardCharsets.UTF_8);
            Files.write(file, new byte[] {(byte) 0xc3, (byte) 0x28}, StandardOpenOption.APPEND);
            byte[] original = Files.readAllBytes(file);
            store.append(second);
            byte[] after = Files.readAllBytes(file);
            check(java.util.Arrays.equals(original, java.util.Arrays.copyOf(after, original.length)), "Existing bytes untouched");
            HistorySnapshot loaded = store.load();
            check(loaded.runs().equals(List.of(first, second)), "Valid rows recovered around corruption");
            check(loaded.status().contains("4 malformed"), "All invalid rows reported");
        });
    }

    private static void unwritable() throws Exception {
        withFile(file -> {
            Files.createDirectory(file); // A directory cannot be opened as the history file, even as admin.
            try (RunHistory history = new RunHistory(new FileRunHistoryStore(file))) {
                RunSummary result = run(0);
                HistorySnapshot snapshot = history.record(result).get(3, TimeUnit.SECONDS);
                check(snapshot.runs().equals(List.of(result)) && snapshot.status().contains("could not be saved"), "Failure retained and visible");
                Files.delete(file);
                snapshot = history.record(result).get(3, TimeUnit.SECONDS);
                check(!snapshot.status().contains("could not") && snapshot.runs().size() == 1, "Storage can recover without duplicate");
            }
            check(new FileRunHistoryStore(file).load().runs().size() == 1, "Recovered save persists");
        });
    }

    private static void readFailure() throws Exception {
        RunHistoryStore broken = new RunHistoryStore() {
            @Override public HistorySnapshot load() throws IOException { throw new IOException("Denied"); }
            @Override public void append(RunSummary run) throws IOException { throw new IOException("Denied"); }
        };
        try (RunHistory history = new RunHistory(broken)) {
            check(history.snapshot().get().status().contains("could not be read"), "Readable error state");
            RunSummary result = run(0);
            history.record(result).get();
            check(history.snapshot().get().runs().equals(List.of(result)), "Later read failure does not discard session record");
        }
    }

    private static void locked() throws Exception {
        withFile(file -> {
            FileRunHistoryStore store = new FileRunHistoryStore(file);
            store.append(run(0));
            byte[] before = Files.readAllBytes(file);
            try (FileChannel channel = FileChannel.open(file, StandardOpenOption.WRITE);
                 var lock = channel.lock()) {
                check(lock.isValid(), "Test holds lock");
                try { store.append(run(1)); throw new AssertionError("Expected busy error"); }
                catch (IOException expected) { check(expected.getMessage().contains("in use"), "Recoverable lock error"); }
            }
            check(java.util.Arrays.equals(before, Files.readAllBytes(file)), "Busy write preserves bytes");
        });
    }

    private static void background() throws Exception {
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        RunHistoryStore slow = new RunHistoryStore() {
            @Override public HistorySnapshot load() throws IOException {
                check(!SwingUtilities.isEventDispatchThread(), "No file I/O on EDT");
                entered.countDown();
                try { if (!release.await(3, TimeUnit.SECONDS)) { throw new IOException("Timed out"); } }
                catch (InterruptedException ex) { Thread.currentThread().interrupt(); throw new IOException(ex); }
                return new HistorySnapshot(List.of(), "");
            }
            @Override public void append(RunSummary run) { check(!SwingUtilities.isEventDispatchThread(), "Save off EDT"); }
        };
        try (RunHistory history = new RunHistory(slow)) {
            SwingUtilities.invokeAndWait(() -> history.snapshot());
            try {
                check(entered.await(1, TimeUnit.SECONDS), "Worker entered storage");
                SwingUtilities.invokeAndWait(() -> check(release.getCount() == 1, "EDT responsive during blocked I/O"));
            } finally { release.countDown(); }
            check(history.record(run(0)).get(3, TimeUnit.SECONDS).runs().size() == 1, "Queued save finishes");
        }
    }

    private static void completion(boolean defeat) throws Exception {
        withFile(file -> {
            RouteView view = new RouteView(); view.loseAtBoss = defeat;
            Instant before = Instant.now();
            try (RunHistory history = new RunHistory(new FileRunHistoryStore(file))) {
                BattleResult result = new GameController(view, new Random(42), history::record).start();
                check(result == (defeat ? BattleResult.PLAYER_LOST : BattleResult.PLAYER_WON), "Terminal result");
                List<RunSummary> runs = history.snapshot().get(3, TimeUnit.SECONDS).runs();
                check(runs.size() == 1, "Exactly one terminal record");
                RunSummary saved = runs.getFirst();
                check(saved.roomsCleared() == view.roomNumber - (defeat ? 1 : 0), "Room count matches completion semantics");
                check(saved.deckSize() == view.player.getDeck().getOwnedCardCount() && saved.deckSize() > 12, "Owned deck, not current hand");
                check(saved.remainingHp() == view.player.getHp() && saved.outcome() == (defeat
                        ? RunSummary.Outcome.DEFEAT : RunSummary.Outcome.VICTORY), "Outcome and final HP");
                check(!saved.completedAt().isBefore(before) && !saved.completedAt().isAfter(Instant.now()), "Completion time captured");
                check(view.chest && view.rest, "Route includes noncombat rooms");
            }
            check(new FileRunHistoryStore(file).load().runs().size() == 1, "Controller record survives restart");
        });
    }

    private static void initialDefeat() {
        RouteView view = new RouteView(); view.loseImmediately = true;
        List<RunSummary> runs = new ArrayList<>();
        check(new GameController(view, new Random(42), runs::add).start() == BattleResult.PLAYER_LOST, "Actual first battle loss");
        check(runs.size() == 1 && runs.getFirst().roomsCleared() == 0 && runs.getFirst().remainingHp() == 0, "No room cleared");
    }

    private static void quits() {
        for (String point : List.of("battle", "reward", "route", "chest", "rest")) {
            RouteView view = new RouteView(); view.quitAt = point;
            List<RunSummary> runs = new ArrayList<>();
            check(new GameController(view, new Random(42), runs::add).start() == BattleResult.PLAYER_QUIT, "Quit at " + point);
            check(runs.isEmpty(), "No abandoned-run record at " + point);
        }
    }

    private static void console() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
             Scanner input = new Scanner("")) {
            new ConsoleView(input, output).showHistory(new HistorySnapshot(List.of(run(0)), "Recovery notice"));
        }
        String text = bytes.toString(StandardCharsets.UTF_8);
        check(text.contains("2026-12-03T02:03:04Z | VICTORY | 4 | 22 | 13") && text.contains("Recovery notice"), "Summary and notice visible");
    }

    /** Fast deterministic room completion isolates controller accounting from combat rules. */
    private static final class RouteView implements GameView {
        private Player player;
        private int roomNumber;
        private boolean chest, rest, boss, loseAtBoss, loseImmediately;
        private String quitAt = "";
        @Override public void showMessage(String text) { }
        @Override public void beginRoom(Player p, int number, String name) {
            check(number < 100, "Route must terminate");
            player = p; roomNumber = number;
            boss = name.startsWith("Boss room");
        }
        @Override public void showBattle(Player p, List<Enemy> enemies) {
            if (!loseImmediately && !(loseAtBoss && boss) && !quitAt.equals("battle")) {
                enemies.forEach(enemy -> enemy.takeDamage(Integer.MAX_VALUE));
            }
        }
        @Override public int chooseCard(List<Card> hand) { return quitAt.equals("battle") ? QUIT : END_TURN; }
        @Override public Enemy chooseTarget(List<Enemy> enemies) { return enemies.getFirst(); }
        @Override public boolean showRest(Player p, int healed) { rest = true; return !quitAt.equals("rest"); }
        @Override public int chooseOption(String title, List<String> options) {
            if (title.startsWith("LEVEL REWARD")) { return quitAt.equals("reward") ? QUIT : 0; }
            if (title.startsWith("CHEST")) { chest = true; return quitAt.equals("chest") ? QUIT : 0; }
            if (title.startsWith("NEXT ROOM")) {
                if (quitAt.equals("route")) { return QUIT; }
                String desired = !chest ? "Chest room" : !rest ? "Rest room" : "Boss room";
                int selected = options.indexOf(desired);
                return selected >= 0 ? selected : (options.getFirst().equals("Boss room") ? 1 : 0);
            }
            return 0;
        }
    }

    private static void withFile(FileTest test) throws Exception {
        Path directory = Files.createTempDirectory("javadungeon-history-");
        try { test.run(directory.resolve("歷史.tsv")); }
        finally {
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) { Files.delete(path); }
            }
        }
    }
    private static void check(boolean ok, String message) { if (!ok) { throw new AssertionError(message); } }
    private static void test(String name, Test action) throws Exception { action.run(); passed++; System.out.println("PASS " + name); }
    @FunctionalInterface private interface Test { void run() throws Exception; }
    @FunctionalInterface private interface FileTest { void run(Path path) throws Exception; }
}
