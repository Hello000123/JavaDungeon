package edu.project.cardgame.app;

import edu.project.cardgame.ui.ConsoleView;
import java.util.Random;
import java.util.Scanner;

public final class Main {
    private Main() { }

    public static void main(String[] args) {
        Random random;
        if (args.length == 0) {
            random = new Random();
        } else if (args.length == 2 && args[0].equals("--seed")) {
            try {
                random = new Random(Long.parseLong(args[1]));
            } catch (NumberFormatException exception) {
                System.err.println("Seed must be a whole number in the signed 64-bit range.");
                System.exit(2);
                return;
            }
        } else {
            System.err.println("Usage: java -jar card-game.jar [--seed NUMBER]");
            System.exit(2);
            return;
        }
        try (Scanner scanner = new Scanner(System.in)) {
            new GameController(new ConsoleView(scanner, System.out), random).start();
        }
    }
}
