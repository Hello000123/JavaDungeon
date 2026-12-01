package edu.project.cardgame.app;

import edu.project.cardgame.ui.ConsoleView;
import edu.project.cardgame.ui.SwingView;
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
            System.err.println("Usage: java -jar card-game-adventure.jar [--console] [--seed NUMBER]");
            System.exit(2);
            return;
        }
        if (!console) {
            playSwing(random);
            return;
        }
        try (Scanner scanner = new Scanner(System.in)) {
            new GameController(new ConsoleView(scanner, System.out), random).start();
        }
    }

    public static void playSwing(Random random) throws Exception {
        FutureTask<SwingView> window = new FutureTask<>(SwingView::new);
        SwingUtilities.invokeAndWait(window);
        SwingView view = window.get();
        view.finish(new GameController(view, random).start());
    }
}
