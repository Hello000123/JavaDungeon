package edu.project.cardgame;

import edu.project.cardgame.card.Card;
import edu.project.cardgame.card.Deck;
import edu.project.cardgame.character.Enemy;
import edu.project.cardgame.character.Player;
import edu.project.cardgame.location.RoomFactory;
import edu.project.cardgame.location.RoomResult;
import edu.project.cardgame.location.RoomType;
import edu.project.cardgame.ui.GameView;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Same seed and actions must reproduce the entire rare-card offer, including order. */
public final class RareCardSeedTests {
    private RareCardSeedTests() { }

    public static void main(String[] args) {
        runAll();
    }

    public static int runAll() {
        for (long seed : new long[] {0, 42, -7}) {
            List<List<String>> expected = chestOffers(seed);
            for (int replay = 0; replay < 5; replay++) {
                List<List<String>> actual = chestOffers(seed);
                if (!expected.equals(actual)) {
                    throw new AssertionError("Identical seed " + seed + " and chest actions produced different rare-card offers."
                            + "\nExpected: " + expected + "\nActual: " + actual);
                }
            }
        }
        System.out.println("PASS Identical seeds and actions reproduce all rare-card offers and their order");
        return 1;
    }

    private static List<List<String>> chestOffers(long seed) {
        Random random = new Random(seed);
        RoomFactory rooms = new RoomFactory(random);
        Player player = new Player("Tester", 60, 3, new Deck(List.of(), random));
        List<List<String>> offers = new ArrayList<>();
        GameView view = new GameView() {
            @Override public void showMessage(String message) { }
            @Override public void showBattle(Player p, List<Enemy> enemies) { }
            @Override public int chooseCard(List<Card> hand) { throw new AssertionError("Unexpected combat"); }
            @Override public Enemy chooseTarget(List<Enemy> enemies) { throw new AssertionError("Unexpected target"); }
            @Override public int chooseOption(String title, List<String> options) {
                if (title.equals("CHEST - choose one reward category")) { return 1; }
                if (title.equals("CHEST RARE CARD")) {
                    if (options.isEmpty()) { throw new AssertionError("No rare-card offers"); }
                    offers.add(List.copyOf(options));
                    return 0;
                }
                throw new AssertionError("Unexpected menu: " + title);
            }
        };
        for (int visit = 0; visit < 8; visit++) {
            rooms.nextOptions(); // Reproduce earlier consumption of the shared game RNG as well.
            if (rooms.create(RoomType.CHEST).enter(player, view) != RoomResult.COMPLETED) {
                throw new AssertionError("Chest visit did not complete");
            }
        }
        if (offers.size() != 8) { throw new AssertionError("Not every chest exposed its rare-card menu"); }
        return List.copyOf(offers);
    }
}
