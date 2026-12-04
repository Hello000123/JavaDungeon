package edu.project.cardgame.app;

import edu.project.cardgame.ui.ConsoleView;
import edu.project.cardgame.ui.SwingView;
import edu.project.cardgame.history.FileRunHistoryStore;
import edu.project.cardgame.history.RunHistory;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;
import javax.swing.SwingUtilities;
import java.util.Random;
import java.util.Scanner;

public final class Main {
    private Main() { }

    public static void main(String[] args) throws Exception {
        List<String> options = new ArrayList<>(List.of(args));
        boolean console = options.remove("--console");
        boolean historyOnly = options.remove("--history");
        Random random;
        if (options.isEmpty()) {
            random = new Random();
        } else if (options.size() == 2 && options.get(0).equals("--seed")) {
            try {
                random = new Random(Long.parseLong(options.get(1)));
            } catch (NumberFormatException exception) {
                System.err.println("Seed must be a whole number in the signed 64-bit range.");
                System.exit(2);
                return;
            }
        } else {
            System.err.println("Usage: java -jar card-game-adventure.jar [--console] [--history] [--seed NUMBER]");
            System.exit(2);
            return;
        }
        if (!console && !historyOnly) {
            playSwing(random);
            return;
        }
        try (RunHistory history = new RunHistory(new FileRunHistoryStore(FileRunHistoryStore.defaultPath()));
             Scanner scanner = new Scanner(System.in)) {
            ConsoleView view = new ConsoleView(scanner, System.out);
            if (historyOnly) {
                view.showHistory(history.snapshot().join());
            } else {
                new GameController(view, random, history::record).start();
                view.showHistory(history.snapshot().join());
            }
        }
    }

    public static void playSwing(Random random) throws Exception {
        try (RunHistory history = new RunHistory(new FileRunHistoryStore(FileRunHistoryStore.defaultPath()))) {
            FutureTask<SwingView> window = new FutureTask<>(() -> new SwingView(history));
            SwingUtilities.invokeAndWait(window);
            SwingView view = window.get();
            // Wait for the player to press Start Game.
            if (!view.showTitleScreen()) {
                view.finish(edu.project.cardgame.combat.BattleResult.PLAYER_QUIT);
                return;
            }
            boolean playAgain;
            do {
                playAgain = view.finish(new GameController(view, random, history::record).start());
            } while (playAgain);
        }
    }
}
