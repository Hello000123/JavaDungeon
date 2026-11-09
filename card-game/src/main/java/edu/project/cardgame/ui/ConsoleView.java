package edu.project.cardgame.ui;

import edu.project.cardgame.card.Card;
import edu.project.cardgame.card.Deck;
import edu.project.cardgame.character.Enemy;
import edu.project.cardgame.character.Player;
import java.io.PrintStream;
import java.util.List;
import java.util.Objects;
import java.util.Scanner;

public final class ConsoleView implements GameView {
    private final Scanner scanner;
    private final PrintStream output;
    private boolean quitRequested;

    public ConsoleView(Scanner scanner, PrintStream output) {
        this.scanner = Objects.requireNonNull(scanner, "scanner");
        this.output = Objects.requireNonNull(output, "output");
    }

    @Override
    public void showMessage(String text) { output.println(text); }

    @Override
    public void showBattle(Player player, List<Enemy> enemies) {
        output.println();
        output.println("------------------------------------------------------------");
        output.printf("%s | HP %d/%d | MP %d/%d | Block %d%n", player.getName(),
                player.getHp(), player.getMaxHp(), player.getMp(), player.getMaxMp(), player.getBlock());
        output.println("Status: " + statusText(player.getStatusDescriptions()));
        Deck deck = player.getDeck();
        output.printf("Draw pile: %d | Hand: %d | Discard: %d%n", deck.getDrawPileSize(),
                deck.getHand().size(), deck.getDiscardPileSize());
        for (Enemy enemy : enemies) {
            output.printf("  %-12s HP %2d/%2d | Block %d | %s%n", enemy.getName(),
                    enemy.getHp(), enemy.getMaxHp(), enemy.getBlock(),
                    enemy.isAlive() ? "Intent: " + enemy.getIntent() : "DEFEATED");
            if (enemy.isAlive() && !enemy.getStatusDescriptions().isEmpty()) {
                output.println("    Status: " + statusText(enemy.getStatusDescriptions()));
            }
        }
    }

    @Override
    public int chooseCard(List<Card> hand) {
        if (quitRequested) {
            return QUIT;
        }
        output.println("\nYour hand (numbers change after playing a card):");
        for (int i = 0; i < hand.size(); i++) {
            Card card = hand.get(i);
            output.printf("  [%d] %-8s %d MP - %s%n", i + 1, card.getName(),
                    card.getCost(), card.getDescription());
        }
        output.println("  [0] End turn    [q] Quit");
        Integer selected = readNumber("Choose a card: ", hand.size());
        return selected == null ? QUIT : selected - 1;
    }

    @Override
    public Enemy chooseTarget(List<Enemy> enemies) {
        if (enemies.isEmpty()) {
            throw new IllegalArgumentException("Target choices must not be empty.");
        }
        for (int i = 0; i < enemies.size(); i++) {
            Enemy enemy = enemies.get(i);
            output.printf("  [%d] %s (HP %d, Block %d)%n", i + 1,
                    enemy.getName(), enemy.getHp(), enemy.getBlock());
        }
        output.println("  [0] Cancel    [q] Quit");
        Integer selected = readNumber("Choose an enemy: ", enemies.size());
        return selected == null || selected == 0 ? null : enemies.get(selected - 1);
    }

    @Override
    public int chooseOption(String title, List<String> options) {
        if (options.isEmpty()) { throw new IllegalArgumentException("A menu needs options."); }
        if (quitRequested) { return QUIT; }
        output.println("\n" + title);
        for (int i = 0; i < options.size(); i++) {
            output.printf("  [%d] %s%n", i + 1, options.get(i));
        }
        output.println("  [q] Quit");
        while (true) {
            Integer selected = readNumber("Choose an option: ", options.size());
            if (selected == null) { return QUIT; }
            if (selected > 0) { return selected - 1; }
            output.println("Choose one of the displayed numbers, or q to quit.");
        }
    }

    private static String statusText(List<String> descriptions) {
        return descriptions.isEmpty() ? "None" : String.join("; ", descriptions);
    }

    private Integer readNumber(String prompt, int maximum) {
        while (!quitRequested) {
            output.print(prompt);
            output.flush();
            if (!scanner.hasNextLine()) {
                quitRequested = true;
                output.println();
                return null;
            }
            String input = scanner.nextLine().trim();
            if (input.equalsIgnoreCase("q")) {
                quitRequested = true;
                return null;
            }
            try {
                int number = Integer.parseInt(input);
                if (number >= 0 && number <= maximum) {
                    return number;
                }
            } catch (NumberFormatException ignored) {
                // Show the same helpful message for letters, decimals and oversized numbers.
            }
            output.printf("Enter a whole number from 0 to %d, or q to quit.%n", maximum);
        }
        return null;
    }
}
