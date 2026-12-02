package edu.project.cardgame.ui;

import edu.project.cardgame.card.Card;
import edu.project.cardgame.card.Deck;
import edu.project.cardgame.character.Enemy;
import edu.project.cardgame.character.Player;
import java.io.IOException;
import java.io.PrintStream;
import java.util.List;
import java.util.Objects;
import java.util.Scanner;
import edu.project.cardgame.history.HistorySnapshot;
import edu.project.cardgame.history.RunSummary;

public final class ConsoleView implements GameView {
    private final Scanner scanner;
    private final PrintStream output;
    private final Runnable clearScreen;
    private boolean quitRequested;

    public ConsoleView(Scanner scanner, PrintStream output) {
        this(scanner, output, output == System.out && System.console() != null
                ? ConsoleView::clearTerminal : () -> { });
    }

    public ConsoleView(Scanner scanner, PrintStream output, Runnable clearScreen) {
        this.scanner = Objects.requireNonNull(scanner, "scanner");
        this.output = Objects.requireNonNull(output, "output");
        this.clearScreen = Objects.requireNonNull(clearScreen, "clearScreen");
    }

    private static void clearTerminal() {
        if (System.getProperty("os.name").startsWith("Windows")) {
            try {
                if (new ProcessBuilder("cmd.exe", "/d", "/c", "cls").inheritIO().start().waitFor() == 0) {
                    return;
                }
            } catch (IOException ignored) {
                // Try the terminal escape sequence if cmd.exe is unavailable.
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        System.out.print("\033[2J\033[H");
        System.out.flush();
    }

    @Override
    public void showMessage(String text) { output.println(text); }

    public void showHistory(HistorySnapshot history) {
        output.println("\nRUN HISTORY (newest first; completion times in UTC)");
        output.println("Completed | Outcome | Rooms cleared | HP remaining | Owned cards");
        for (RunSummary run : history.runs()) {
            output.printf("%s | %s | %d | %d | %d%n", run.completedAt(), run.outcome(),
                    run.roomsCleared(), run.remainingHp(), run.deckSize());
        }
        if (history.runs().isEmpty()) { output.println("No completed runs available."); }
        if (!history.status().isEmpty()) { output.println(history.status()); }
    }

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
                    enemy.isAlive() ? "Intent (after status effects): " + enemy.getIntent() : "DEFEATED");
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
        Integer selected = readNumber("Choose a card: ", 0, hand.size());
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
        Integer selected = readNumber("Choose an enemy: ", 0, enemies.size());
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
        Integer selected = readNumber("Choose an option: ", 1, options.size());
        return selected == null ? QUIT : selected - 1;
    }

    private static String statusText(List<String> descriptions) {
        return descriptions.isEmpty() ? "None" : String.join("; ", descriptions);
    }

    private Integer readNumber(String prompt, int minimum, int maximum) {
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
                clearScreen.run();
                return null;
            }
            try {
                int number = Integer.parseInt(input);
                if (number >= minimum && number <= maximum) {
                    clearScreen.run();
                    return number;
                }
            } catch (NumberFormatException ignored) {
                // Show the same helpful message for letters, decimals and oversized numbers.
            }
            output.printf("Enter a whole number from %d to %d, or q to quit.%n", minimum, maximum);
        }
        return null;
    }
}
