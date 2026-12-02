package edu.project.cardgame;

import edu.project.cardgame.card.*;
import edu.project.cardgame.character.*;
import edu.project.cardgame.ui.*;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Scanner;

public final class DeckOverviewTests {
    private DeckOverviewTests() { }
    public static int runAll() {
        test("Overview groups copies but separates cost, effect, target and implementation", DeckOverviewTests::grouping);
        test("Overview combines filtering with both deterministic sort orders", DeckOverviewTests::sorting);
        test("Overview weights MP and composition by physical copies", DeckOverviewTests::statistics);
        test("Overview handles empty decks and empty filters", DeckOverviewTests::empty);
        test("Overview snapshot is immutable and fresh snapshots include rewards", DeckOverviewTests::rewards);
        test("Inspection preserves card identities, piles, RNG and player state", DeckOverviewTests::noMutation);
        test("Console deck commands preserve pending card, target and menu choices", DeckOverviewTests::console);
        test("Console reward inspection sees the newly added card", DeckOverviewTests::consoleReward);
        test("Console deck EOF and quit exit without selecting an action", DeckOverviewTests::consoleQuit);
        return 9;
    }
    private static void test(String title, Runnable test) { test.run(); System.out.println("PASS " + title); }
    private static void check(boolean condition, String message) { if (!condition) { throw new AssertionError(message); } }
    private static DeckOverview snapshot(List<? extends Card> cards) { return new DeckOverview(cards); }
    private static void grouping() {
        List<Card> cards = List.of(new AttackCard("Same", 1, 6), new AttackCard("Same", 1, 6),
                new AttackCard("Same", 2, 6), new AttackCard("Same", 1, 7),
                new AreaAttackCard("Same", 1, 6), new BlockCard("Same", 1, 6),
                new PoisonCard("Same", 1, 3, 2), new PoisonCard("Same", 1, 3, 3));
        var entries = snapshot(cards).entries(null, DeckOverview.Sort.NAME);
        check(entries.size() == 7, "Different definitions must remain distinct");
        check(entries.stream().filter(e -> e.count() == 2).count() == 1, "Exactly one duplicate group");
        check(cards.get(0) != cards.get(1) && !cards.get(0).equals(cards.get(1)), "Physical identity preserved");
        check(snapshot(List.of(new WeakAttackCard(), new HealCard("Heal", 1, 5),
                new DoubleAttackCard("Empower", 1))).composition().stream().filter(c -> c.count() == 1).count() == 3,
                "Weak attack, healing and status categories");
    }
    private static void sorting() {
        List<Card> cards = new ArrayList<>(List.of(new AttackCard("Z", 0, 3), new AttackCard("A", 2, 3),
                new AttackCard("A", 1, 4), new AttackCard("A", 1, 3), new BlockCard("First", 0, 4)));
        var overview = snapshot(cards);
        var byName = overview.entries(CardCategory.ATTACK, DeckOverview.Sort.NAME);
        var byMp = overview.entries(CardCategory.ATTACK, DeckOverview.Sort.MP);
        check(byName.size() == 4 && byName.get(0).definition().name().equals("A")
                && byName.get(0).definition().cost() == 1 && byName.get(2).definition().cost() == 2, "Name then MP");
        check(byMp.get(0).definition().name().equals("Z") && byMp.get(3).definition().cost() == 2, "MP then name");
        Collections.reverse(cards);
        check(byName.equals(snapshot(cards).entries(CardCategory.ATTACK, DeckOverview.Sort.NAME)), "Stable effect ties");
        check(byMp.equals(snapshot(cards).entries(CardCategory.ATTACK, DeckOverview.Sort.MP)), "Stable MP order");
        check(overview.entries(null, DeckOverview.Sort.NAME).size() == 5, "All types restores rows");
    }
    private static void statistics() {
        var overview = snapshot(List.of(new AttackCard("A", 1, 3), new AttackCard("A", 1, 3),
                new AttackCard("A", 1, 3), new BlockCard("B", 5, 8)));
        check(overview.totalCards() == 4 && overview.averageCost() == 2.0, "Copies weight average, not groups");
        var attack = overview.composition().get(CardCategory.ATTACK.ordinal());
        check(attack.count() == 3 && attack.percent() == 75.0, "Composition uses all copies");
        overview.entries(CardCategory.DEFENCE, DeckOverview.Sort.MP);
        check(overview.totalCards() == 4 && overview.averageCost() == 2.0, "Filter cannot change whole-deck totals");
        check(overview.composition().stream().mapToLong(DeckOverview.Composition::count).sum() == 4, "Exclusive categories");
    }
    private static void empty() {
        var overview = snapshot(List.of());
        check(overview.totalCards() == 0 && overview.averageCost() == 0 && overview.entries(null, DeckOverview.Sort.MP).isEmpty(), "Empty totals");
        check(overview.composition().stream().allMatch(c -> c.count() == 0 && c.percent() == 0), "Empty percentages");
        check(snapshot(List.of(new AttackCard("A", 1, 3))).entries(CardCategory.HEALING, DeckOverview.Sort.NAME).isEmpty(), "No filter matches");
    }
    private static void rewards() {
        Deck deck = new Deck(List.of(new AttackCard("A", 1, 3)), new Random(1));
        var old = snapshot(deck.getOwnedCards());
        deck.addCard(new AttackCard("A", 1, 3));
        var fresh = snapshot(deck.getOwnedCards());
        check(old.totalCards() == 1 && fresh.totalCards() == 2 && fresh.entries(null, DeckOverview.Sort.NAME).get(0).count() == 2, "Refresh rewards");
        try { fresh.entries(null, DeckOverview.Sort.NAME).clear(); throw new AssertionError("Mutable entries"); }
        catch (UnsupportedOperationException expected) { /* immutable */ }
        try { fresh.composition().clear(); throw new AssertionError("Mutable composition"); }
        catch (UnsupportedOperationException expected) { /* immutable */ }
    }
    private static void noMutation() {
        List<Card> cards = List.of(new AttackCard("A", 1, 3), new BlockCard("B", 1, 4), new WeakAttackCard());
        Deck deck = new Deck(cards, new Random(20));
        Deck control = new Deck(cards, new Random(20));
        Player p = new Player("Hero", 30, 3, deck);
        deck.startBattle(); control.startBattle(); deck.draw(2); control.draw(2);
        deck.discard(deck.getHand().get(0)); control.discard(control.getHand().get(0));
        var hand = deck.getHand(); int hp = p.getHp(), mp = p.getMp(), draw = deck.getDrawPileSize(), discard = deck.getDiscardPileSize();
        for (int i = 0; i < 4; i++) {
            var overview = snapshot(deck.getOwnedCards());
            overview.entries(CardCategory.ATTACK, DeckOverview.Sort.MP); overview.summary(); overview.compositionText();
        }
        check(hand.equals(deck.getHand()) && hp == p.getHp() && mp == p.getMp()
                && draw == deck.getDrawPileSize() && discard == deck.getDiscardPileSize(), "Inspection cannot mutate gameplay");
        deck.discardHand(); control.discardHand(); deck.draw(6); control.draw(6);
        check(deck.getHand().equals(control.getHand()), "Inspection cannot consume RNG");
    }
    private static Player player() { return new Player("Hero", 30, 3, new Deck(List.of(new AttackCard("A", 1, 3)), new Random(1))); }
    private static ConsoleView view(String input, ByteArrayOutputStream out) {
        return new ConsoleView(new Scanner(input), new PrintStream(out, true, StandardCharsets.UTF_8));
    }
    private static void console() {
        Player p = player(); p.getDeck().startBattle(); p.getDeck().draw(1);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ConsoleView view = view("d\nm\n4\na\nr\nb\n1\nd\nb\n0\nd\nb\n2\n", out);
        view.beginRoom(p, 1, "Test");
        check(view.chooseCard(p.getDeck().getHand()) == 0, "Card choice preserved");
        check(view.chooseTarget(List.of(new Goblin("Enemy", 10, 1))) == null, "Target cancel preserved");
        check(view.chooseOption("NEXT ROOM", List.of("One", "Two")) == 1, "Menu choice preserved");
        check(p.getMp() == 3 && p.getHp() == 30 && p.getDeck().getHand().size() == 1, "Console inspection has no effect");
        String text = out.toString(StandardCharsets.UTF_8);
        check(text.contains("Filter: Defence | Sort: MP, then name") && text.contains("Shown: 0 copies / 0 definitions")
                && text.contains("Filter: All types | Sort: Name, then MP"), "Combined filter/sort and reset");
    }
    private static void consoleReward() {
        Player p = player(); ByteArrayOutputStream out = new ByteArrayOutputStream();
        ConsoleView view = view("d\nb\n1\nd\nb\n1\n", out); view.beginRoom(p, 1, "Reward");
        check(CardRewards.offer(p, view, new Random(1)), "Accept reward after inspecting");
        check(view.chooseOption("NEXT ROOM", List.of("One", "Two")) == 0, "Route pending");
        check(out.toString(StandardCharsets.UTF_8).contains("Whole deck: 2 cards"), "Next view includes reward");
    }
    private static void consoleQuit() {
        for (String input : List.of("d\n", "d\nq\n", "d\ninvalid\nb\nq\n")) {
            ConsoleView view = view(input, new ByteArrayOutputStream()); view.beginRoom(player(), 1, "Test");
            check(view.chooseOption("Route", List.of("One")) == GameView.QUIT, "EOF/quit never picks an option");
        }
    }
}
