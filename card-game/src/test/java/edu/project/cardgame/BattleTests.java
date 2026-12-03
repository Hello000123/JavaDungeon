package edu.project.cardgame;

import edu.project.cardgame.card.*;
import edu.project.cardgame.character.*;
import edu.project.cardgame.combat.*;
import edu.project.cardgame.exception.InvalidActionException;
import edu.project.cardgame.ui.*;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Scanner;
import java.util.function.Function;

/** Dependency-free behavioral checks. Run by build.ps1; no JUnit download needed. */
public final class BattleTests {
    private static int passed;

    private BattleTests() { }

    public static void main(String[] args) throws Exception {
        test("Damage, block, HP bounds and healing", BattleTests::damageAndBlock);
        test("MP spending and reset", BattleTests::mana);
        test("Attack and block dispatch through Card", BattleTests::cards);
        test("Goblin and Guard dispatch through Enemy", BattleTests::enemies);
        test("Boss intent matches its repeating attack/block/heavy pattern", BattleTests::bossPattern);
        test("Deck reshuffles without losing physical copies", BattleTests::deck);
        test("Card actions require an active player turn", BattleTests::inactiveBattle);
        test("Rejected active actions leave all state unchanged", BattleTests::invalidActions);
        test("Lethal last hit ends battle before enemies act", BattleTests::immediateVictory);
        test("Defeated enemies are skipped", BattleTests::skipDeadEnemy);
        test("Player death stops remaining enemy actions", BattleTests::immediateDefeat);
        test("Next turn restores MP, draws cards and retains unused block", BattleTests::nextTurn);
        test("Already finished initial states need no input", BattleTests::initialResults);
        test("Cancelling a target spends no card or MP", BattleTests::cancelTarget);
        test("Cancel then retry preserves Empower and consumes it exactly once", BattleTests::cancelThenRetry);
        test("Console handles invalid input, cancel, quit and EOF", BattleTests::consoleInput);
        test("Console clears accepted actions and keeps current prompts and results", BattleTests::consoleRefresh);
        test("Combat notifies attack and hurt sound callbacks accurately", BattleTests::combatSoundCallbacks);
        test("Closing during an enemy animation quits without defeat or history", BattleTests::closeDuringEnemyAnimation);
        passed += RewardStatusTests.runAll();
        passed += RareCardSeedTests.runAll();
        passed += AdventureTests.runAll();
        passed += RunHistoryTests.runAll();
        passed += DeckOverviewTests.runAll();
        System.out.println("PASS: " + passed + " behavioral tests.");
    }

    private static void damageAndBlock() throws Exception {
        Player player = player(List.of());
        player.addBlock(5);
        player.takeDamage(3);
        check(player.getHp() == 30 && player.getBlock() == 2, "Block absorbs damage first");
        player.takeDamage(8);
        check(player.getHp() == 24 && player.getBlock() == 0, "Excess damage reaches HP");
        player.heal(Integer.MAX_VALUE);
        check(player.getHp() == 30, "Healing clamps to max without overflow");
        expect(IllegalArgumentException.class, () -> player.takeDamage(-1));
        expect(IllegalArgumentException.class, () -> player.addBlock(-1));
        player.takeDamage(Integer.MAX_VALUE);
        check(player.getHp() == 0 && !player.isAlive(), "HP clamps at zero");
    }

    private static void mana() throws Exception {
        Player player = player(List.of());
        player.spendMana(3);
        expect(IllegalArgumentException.class, () -> player.spendMana(1));
        expect(IllegalArgumentException.class, () -> player.spendMana(-1));
        check(player.getMp() == 0, "Rejected spends leave MP unchanged");
        player.resetMana();
        check(player.getMp() == 3, "MP restored");
    }

    private static void cards() throws Exception {
        Player player = player(List.of());
        Enemy enemy = new Goblin("Target", 20, 1);
        Card attack = new AttackCard("Strike", 1, 6);
        Card defend = new BlockCard("Defend", 1, 5);
        enemy.addBlock(2);
        attack.applyEffect(player, enemy);
        defend.applyEffect(player, player);
        check(enemy.getHp() == 16 && player.getBlock() == 5, "Different overridden effects");
        check(player.getMp() == 3, "Effect method does not spend MP itself");
        expect(IllegalArgumentException.class, () -> attack.applyEffect(player, player));
        expect(IllegalArgumentException.class, () -> defend.applyEffect(player, enemy));
    }

    private static void enemies() {
        Player player = player(List.of());
        Enemy goblin = new Goblin("Goblin", 10, 4);
        Enemy guard = new Guard("Guard", 10, 7);
        goblin.takeTurn(player);
        guard.takeTurn(player);
        check(player.getHp() == 26 && guard.getBlock() == 6, "Goblin attacks; Guard blocks first");
        guard.onTurnStart();
        guard.takeTurn(player);
        check(player.getHp() == 19 && guard.getBlock() == 0, "Guard next attacks and old block expires");
    }

    private static void bossPattern() {
        Player player = new Player("Player", 100, 3, new Deck(List.of(), new Random(1)));
        Enemy boss = new Boss("Boss", 60, 6);
        check(boss.getIntent().equals("Attack for 6"), "Initial attack is announced");
        boss.takeTurn(player);
        check(player.getHp() == 94 && boss.getIntent().equals("Gain 8 block"), "First attack resolves");
        boss.onTurnStart();
        boss.takeTurn(player);
        check(boss.getBlock() == 8 && player.getHp() == 94
                && boss.getIntent().equals("Heavy attack for 12"), "Defense then heavy intent");
        player.addBlock(5);
        boss.onTurnStart();
        boss.takeTurn(player);
        check(boss.getBlock() == 0 && player.getHp() == 87 && player.getBlock() == 0,
                "Heavy attack respects player block; boss block expires");
        check(boss.getIntent().equals("Attack for 6"), "Pattern repeats");
        boss.takeTurn(player);
        boss.clearBattleState();
        check(boss.getIntent().equals("Attack for 6"), "Reset restores initial pattern");
        boss.takeDamage(60);
        boss.takeTurn(player);
        check(player.getHp() == 81 && boss.getIntent().equals("Attack for 6"), "Dead boss cannot act");
    }

    private static void deck() throws Exception {
        Card first = new AttackCard("Strike", 1, 6);
        Card second = new AttackCard("Strike", 1, 6);
        Deck deck = new Deck(List.of(first, second), new Random(1));
        deck.startBattle();
        deck.draw(5);
        check(deck.getHand().size() == 2, "Small decks draw only available cards");
        List<Card> snapshot = deck.getHand();
        expect(UnsupportedOperationException.class, () -> snapshot.clear());
        deck.discard(first);
        check(deck.containsInHand(second) && !deck.containsInHand(first), "Discard exact physical copy");
        check(snapshot.size() == 2, "Snapshot does not change with hand");
        deck.draw(5);
        check(deck.getHand().size() == 2 && deck.containsInHand(first), "Reshuffle discard when draw empty");
        for (int i = 0; i < 30; i++) {
            deck.discardHand();
            deck.draw(5);
            check(deck.getHand().size() == 2 && deck.containsInHand(first)
                    && deck.containsInHand(second) && deck.getDiscardPileSize() == 0
                    && deck.getDrawPileSize() == 0, "No card lost or duplicated");
        }
        expect(IllegalArgumentException.class, () -> new Deck(List.of(first, first), new Random()));
        expect(IllegalArgumentException.class, () -> deck.draw(-1));
        deck.startBattle();
        check(deck.getHand().isEmpty() && deck.getDrawPileSize() == 2, "New battle resets piles");
        Deck empty = new Deck(List.of(), new Random());
        empty.startBattle();
        empty.draw(5);
        check(empty.getHand().isEmpty(), "Empty deck terminates drawing");
    }

    private static void inactiveBattle() throws Exception {
        Card card = new AttackCard("Strike", 1, 6);
        Player player = player(List.of(card));
        Enemy enemy = new Goblin("Target", 20, 1);
        BattleController battle = new BattleController(player, List.of(enemy), new TestView());
        expect(InvalidActionException.class, () -> battle.playCard(card, enemy));
        check(player.getMp() == 3 && enemy.getHp() == 20, "Pre-battle rejection has no effect");
        expect(IllegalArgumentException.class, () -> new BattleController(player, List.of(), new TestView()));
    }

    private static void invalidActions() {
        Card attack = new AttackCard("Strike", 1, 6);
        Card costly = new AttackCard("Costly", 4, 6);
        Card defend = new BlockCard("Defend", 1, 5);
        Player player = player(List.of(attack, costly, defend));
        Enemy enemy = new Goblin("Target", 100, 1);
        Enemy outsider = new Goblin("Outsider", 10, 1);
        Enemy dead = new Goblin("Dead", 1, 1);
        dead.takeDamage(1);
        TestView view = new TestView();
        BattleController battle = new BattleController(player, List.of(enemy, dead), view);
        view.choose = hand -> {
            try {
                expect(InvalidActionException.class, () -> battle.playCard(null, enemy));
                expect(InvalidActionException.class, () -> battle.playCard(new AttackCard("Fake", 1, 6), enemy));
                expect(InvalidActionException.class, () -> battle.playCard(attack, null));
                expect(InvalidActionException.class, () -> battle.playCard(attack, player));
                expect(InvalidActionException.class, () -> battle.playCard(attack, outsider));
                expect(InvalidActionException.class, () -> battle.playCard(attack, dead));
                expect(InvalidActionException.class, () -> battle.playCard(defend, enemy));
                expect(InvalidActionException.class, () -> battle.playCard(costly, enemy));
                check(player.getMp() == 3 && player.getHp() == 30 && player.getBlock() == 0
                        && enemy.getHp() == 100 && outsider.getHp() == 10
                        && hand.equals(player.getDeck().getHand())
                        && player.getDeck().getDiscardPileSize() == 0, "Rejected actions are atomic");
                battle.playCard(attack, enemy);
                check(player.getMp() == 2 && enemy.getHp() == 94
                        && player.getDeck().getDiscardPileSize() == 1, "Valid play pays and discards once");
                expect(InvalidActionException.class, () -> battle.playCard(attack, enemy));
                check(player.getMp() == 2 && enemy.getHp() == 94, "Cannot replay discarded card");
            } catch (Exception exception) {
                throw new AssertionError(exception);
            }
            return GameView.QUIT;
        };
        check(battle.run() == BattleResult.PLAYER_QUIT, "Quit result");
        check(battle.getPhase() == BattlePhase.FINISHED, "Quit finishes battle");
    }

    private static void immediateVictory() throws Exception {
        Player player = player(List.of(new AttackCard("Strike", 1, 6)));
        CountingEnemy enemy = new CountingEnemy("Target", 6, 99);
        TestView view = new TestView();
        view.choose = hand -> 0;
        BattleController battle = new BattleController(player, List.of(enemy), view);
        check(battle.run() == BattleResult.PLAYER_WON, "Killing last enemy wins");
        check(enemy.actions == 0 && player.getHp() == 30, "No extra enemy action after victory");
        expect(IllegalStateException.class, battle::run);
    }

    private static void skipDeadEnemy() {
        Player player = player(List.of(new AttackCard("Strike", 1, 6)));
        CountingEnemy first = new CountingEnemy("First", 6, 99);
        CountingEnemy second = new CountingEnemy("Second", 20, 2);
        TestView view = new TestView();
        int[] choices = {0};
        view.choose = hand -> switch (choices[0]++) {
            case 0 -> 0;
            case 1 -> GameView.END_TURN;
            default -> GameView.QUIT;
        };
        new BattleController(player, List.of(first, second), view).run();
        check(first.actions == 0 && second.actions == 1 && player.getHp() == 28, "Only living enemies act");
    }

    private static void immediateDefeat() {
        Player player = new Player("Player", 5, 3, new Deck(List.of(), new Random(1)));
        CountingEnemy first = new CountingEnemy("First", 10, 10);
        CountingEnemy second = new CountingEnemy("Second", 10, 10);
        CountingEnemy third = new CountingEnemy("Third", 10, 10);
        TestView view = new TestView();
        view.choose = hand -> GameView.END_TURN;
        BattleController battle = new BattleController(player, List.of(first, second, third), view);
        check(battle.run() == BattleResult.PLAYER_LOST, "Defeat result");
        check(first.actions == 1 && second.actions == 0 && third.actions == 0, "Stop immediately on death");
    }

    private static void nextTurn() {
        Player player = player(List.of(new BlockCard("Defend", 1, 5)));
        CountingEnemy enemy = new CountingEnemy("Target", 10, 2);
        TestView view = new TestView();
        int[] choices = {0};
        view.choose = hand -> {
            int call = choices[0]++;
            if (call == 0) { return 0; }
            if (call == 1) {
                check(player.getMp() == 2 && player.getBlock() == 5 && hand.isEmpty(), "Block card applied");
                return GameView.END_TURN;
            }
            check(player.getHp() == 30 && player.getBlock() == 3 && player.getMp() == 3
                    && hand.size() == 1, "Unused block carries into the next turn");
            return GameView.QUIT;
        };
        BattleController battle = new BattleController(player, List.of(enemy), view);
        battle.run();
        check(battle.getRound() == 2 && enemy.actions == 1, "Round advanced exactly once");
        check(player.getBlock() == 0, "Remaining block clears when combat ends");
    }

    private static void initialResults() {
        Player player = player(List.of());
        Enemy dead = new Goblin("Dead", 1, 1);
        dead.takeDamage(1);
        TestView view = new TestView();
        view.choose = hand -> { throw new AssertionError("No input expected"); };
        check(new BattleController(player, List.of(dead), view).run() == BattleResult.PLAYER_WON, "Dead enemies win immediately");
        player.takeDamage(30);
        check(new BattleController(player, List.of(dead), view).run() == BattleResult.PLAYER_LOST, "Loss takes precedence");
    }

    private static void cancelTarget() {
        Player player = player(List.of(new AttackCard("Strike", 1, 6)));
        Enemy enemy = new Goblin("Target", 20, 2);
        TestView view = new TestView();
        int[] choices = {0};
        view.choose = hand -> {
            if (choices[0]++ == 0) { return 0; }
            check(player.getMp() == 3 && hand.size() == 1 && enemy.getHp() == 20, "Cancel is free");
            return GameView.QUIT;
        };
        view.target = enemies -> null;
        new BattleController(player, List.of(enemy), view).run();
    }

    private static void cancelThenRetry() {
        Card empower = new DoubleAttackCard("Empower", 1);
        Card first = new AttackCard("First", 1, 6);
        Card second = new AttackCard("Second", 1, 6);
        Player player = player(List.of(empower, first, second));
        CountingEnemy enemy = new CountingEnemy("Target", 100, 2);
        TestView view = new TestView();
        int[] choices = {0};
        int[] targets = {0};
        view.target = enemies -> targets[0]++ == 0 ? null : enemy;
        view.choose = hand -> {
            switch (choices[0]++) {
                case 0: return hand.indexOf(empower);
                case 1: return hand.indexOf(first);
                case 2:
                    check(player.getMp() == 2 && hand.contains(first) && hand.contains(second)
                            && player.getDeck().getDiscardPileSize() == 1 && enemy.getHp() == 100
                            && player.getStatusDescriptions().size() == 1 && enemy.actions == 0,
                            "Cancellation preserves resources, Empower and the current turn");
                    return hand.indexOf(first);
                case 3:
                    check(player.getMp() == 1 && !hand.contains(first) && enemy.getHp() == 88
                            && player.getDeck().getDiscardPileSize() == 2
                            && player.getStatusDescriptions().isEmpty(),
                            "Retry pays once and doubles exactly one attack");
                    return hand.indexOf(second);
                default:
                    check(hand.isEmpty() && player.getMp() == 0 && enemy.getHp() == 82
                            && player.getDeck().getDiscardPileSize() == 3 && enemy.actions == 0,
                            "Following attack has normal damage and no extra turn was taken");
                    return GameView.QUIT;
            }
        };
        check(new BattleController(player, List.of(enemy), view).run() == BattleResult.PLAYER_QUIT,
                "Cancel/retry scenario exits normally");
        check(choices[0] == 5 && targets[0] == 3, "Every regression step was exercised");
    }

    private static void consoleInput() {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(buffer, true, StandardCharsets.UTF_8);
        List<Card> hand = List.of(new AttackCard("Strike", 1, 6));
        ConsoleView view = new ConsoleView(new Scanner("abc\n-4\n999999999999999\n2\n1\n0\nq\n"), output);
        check(view.chooseCard(hand) == 0, "Bad choices reprompt until valid");
        check(view.chooseTarget(List.of(new Goblin("Target", 10, 1))) == null, "Target 0 cancels");
        check(view.chooseCard(hand) == GameView.QUIT, "q exits");
        check(buffer.toString(StandardCharsets.UTF_8).contains("Enter a whole number"), "Useful error message");
        ConsoleView eof = new ConsoleView(new Scanner(""), output);
        check(eof.chooseCard(hand) == GameView.QUIT, "EOF exits at card prompt");
        ConsoleView eofTarget = new ConsoleView(new Scanner(""), output);
        check(eofTarget.chooseTarget(List.of(new Goblin("Target", 10, 1))) == null
                && eofTarget.chooseCard(hand) == GameView.QUIT, "EOF at target exits without spending");
        ConsoleView menu = new ConsoleView(new Scanner("bad\n0\n4\n2\nq\n"), output);
        check(menu.chooseOption("Rooms", List.of("Chest", "Rest")) == 1, "Menu validates and selects option");
        check(menu.chooseOption("Rooms", List.of("Chest", "Rest")) == GameView.QUIT, "Menu quit");
        check(new ConsoleView(new Scanner(""), output).chooseOption("Rooms", List.of("Chest")) == GameView.QUIT, "Menu EOF");
    }

    private static void consoleRefresh() {
        ByteArrayOutputStream screen = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(screen, true, StandardCharsets.UTF_8);
        List<String> frames = new ArrayList<>();
        ConsoleView view = new ConsoleView(new Scanner("1\n0\n0\n1\n1\nq\n"), output, () -> {
            frames.add(screen.toString(StandardCharsets.UTF_8));
            screen.reset();
        });
        Player p = player(List.of(new AttackCard("Strike", 1, 6)));
        new BattleController(p, List.of(new Goblin("Target", 20, 1)), view).run();
        check(frames.size() == 6, "Each accepted input clears once");
        check(frames.get(1).contains("Choose an enemy") && !frames.get(1).contains("Your hand"),
                "Target prompt replaces the hand");
        check(frames.get(2).contains("cancelled") && frames.get(2).contains("Choose a card"),
                "Cancellation and the next choice are visible together");
        check(frames.get(3).contains("Round 2") && frames.get(3).contains("HP 29/30"),
                "Ending the turn shows the new round and updated HP");
        check(frames.get(5).contains("Played Strike") && frames.get(5).contains("HP 20 -> 14")
                && frames.get(5).contains("Choose a card"), "Attack result survives until the next choice");

        frames.clear();
        ConsoleView menu = new ConsoleView(new Scanner("0\nbad\n1\n"), output, () -> {
            frames.add(screen.toString(StandardCharsets.UTF_8));
            screen.reset();
        });
        check(menu.chooseOption("Rooms", List.of("Chest")) == 0 && frames.size() == 1
                && frames.get(0).contains("Rooms") && frames.get(0).contains("Enter a whole number from 1"),
                "Invalid menu input preserves choices and feedback until a valid selection");
    }

    private static Player player(List<Card> cards) {
        return new Player("Player", 30, 3, new Deck(cards, new Random(1)));
    }

    private static void combatSoundCallbacks() {
        Player p = player(List.of(new BlockCard("Defend", 1, 5), new AttackCard("Strike", 1, 6)));
        Goblin goblin = new Goblin("Goblin", 20, 4);
        Guard guard = new Guard("Guard", 24, 7);
        int[] attacks = {0};
        int[] hurts = {0};
        List<String> animated = new ArrayList<>();
        int[] step = {0};
        TestView view = new TestView() {
            @Override public void onPlayerAttack() { attacks[0]++; }
            @Override public void onPlayerHurt() { hurts[0]++; }
            @Override public boolean showEnemyAction(Player player, List<Enemy> enemies, Enemy actor, String intent,
                                                     int hpLost, int blockLost, boolean attacked) {
                animated.add(actor.getName() + ":" + attacked + ":" + hpLost + ":" + blockLost);
                return true;
            }
        };
        view.choose = hand -> switch (step[0]++) {
            case 0 -> indexOf(hand, "Defend"); // Defense should not trigger attack SFX
            case 1 -> GameView.END_TURN;       // Goblin attacks into 5 block (attacked=true, blockLost=4); Guard gains block (attacked=false)
            case 2 -> indexOf(hand, "Strike"); // Attack triggers attack SFX
            case 3 -> GameView.END_TURN;       // Goblin hits HP (hpLost=3, blockLost=1); Guard attacks HP (hpLost=7)
            default -> GameView.QUIT;
        };
        BattleResult result = new BattleController(p, List.of(goblin, guard), view).run();
        check(result == BattleResult.PLAYER_QUIT, "Test run ended by quit");
        check(attacks[0] == 1, "Attack callback fires once for Strike and not for Defend");
        check(hurts[0] == 3, "Hurt callback fires on every enemy attack against the player");
        check(animated.equals(List.of(
                "Goblin:true:0:4", "Guard:false:0:0",
                "Goblin:true:3:1", "Guard:true:7:0")),
                "Enemies animate one by one in order with exact damage/block deltas: " + animated);
    }

    private static void closeDuringEnemyAnimation() {
        // Battle level: closing during the first enemy's animation stops the remaining enemies.
        Player p = new Player("Player", 5, 3, new Deck(List.of(new AttackCard("Strike", 1, 1)), new Random(1)));
        CountingEnemy first = new CountingEnemy("First", 30, 4);
        CountingEnemy second = new CountingEnemy("Second", 30, 4);
        int[] animations = {0};
        TestView view = new TestView() {
            @Override public boolean showEnemyAction(Player player, List<Enemy> enemies, Enemy actor, String intent,
                                                     int hpLost, int blockLost, boolean attacked) {
                animations[0]++;
                return false; // Window closed during this animation.
            }
        };
        view.choose = hand -> GameView.END_TURN;
        BattleResult result = new BattleController(p, List.of(first, second), view).run();
        check(result == BattleResult.PLAYER_QUIT, "Closing during an enemy animation quits instead of losing");
        check(first.actions == 1 && second.actions == 0 && animations[0] == 1 && p.getHp() == 1,
                "Remaining enemies do not act after the window closes");

        // Full run: the window closes while the player is alive; no history entry may be created.
        List<edu.project.cardgame.history.RunSummary> runs = new ArrayList<>();
        int[] enemyTurns = {0};
        TestView closing = new TestView() {
            @Override public boolean showEnemyAction(Player player, List<Enemy> enemies, Enemy actor, String intent,
                                                     int hpLost, int blockLost, boolean attacked) {
                return ++enemyTurns[0] < 6; // Close during the sixth enemy action.
            }
            @Override public int chooseOption(String title, List<String> options) { return QUIT; }
        };
        closing.choose = hand -> GameView.END_TURN;
        BattleResult full = new edu.project.cardgame.app.GameController(closing, new Random(4096), runs::add).start();
        check(full == BattleResult.PLAYER_QUIT && runs.isEmpty(),
                "Closing during an animation records no run history: " + full + " " + runs);
    }

    private static int indexOf(List<Card> hand, String name) {
        for (int i = 0; i < hand.size(); i++) {
            if (hand.get(i).getName().equals(name)) { return i; }
        }
        throw new AssertionError("Missing card in hand: " + name);
    }

    private static void check(boolean condition, String message) {
        if (!condition) { throw new AssertionError(message); }
    }

    private static void expect(Class<? extends Throwable> type, CheckedAction action) throws Exception {
        try {
            action.run();
        } catch (Throwable exception) {
            if (type.isInstance(exception)) { return; }
            throw new AssertionError("Expected " + type.getSimpleName() + " but got " + exception, exception);
        }
        throw new AssertionError("Expected " + type.getSimpleName());
    }

    private static void test(String name, CheckedAction action) throws Exception {
        action.run();
        passed++;
        System.out.println("PASS " + name);
    }

    @FunctionalInterface
    private interface CheckedAction { void run() throws Exception; }

    private static final class CountingEnemy extends Enemy {
        private int actions;
        private CountingEnemy(String name, int hp, int damage) { super(name, hp, damage); }
        @Override public void takeTurn(Player target) { actions++; attack(target); }
        @Override public String getIntent() { return "Attack for " + getBaseDamage(); }
    }

    private static class TestView implements GameView {
        private Function<List<Card>, Integer> choose = hand -> QUIT;
        private Function<List<Enemy>, Enemy> target = enemies -> enemies.get(0);
        private final List<String> messages = new ArrayList<>();
        private List<Enemy> lastEnemies = List.of();
        @Override public void showMessage(String text) { messages.add(text); }
        @Override public void showBattle(Player player, List<Enemy> enemies) {
            if (lastEnemies.isEmpty() || lastEnemies.get(0) != enemies.get(0)) {
                check(player.getMp() == player.getMaxMp() && player.getBlock() == 0,
                        "Each battle starts with full MP and no old block");
                check(player.getDeck().getHand().size() == Math.min(5, player.getDeck().getOwnedCardCount()),
                        "Each battle starts with a fresh hand");
                check(player.getDeck().getDrawPileSize() + player.getDeck().getHand().size()
                        + player.getDeck().getDiscardPileSize() == player.getDeck().getOwnedCardCount(),
                        "Deck card count conserved at new encounter");
            }
            lastEnemies = enemies;
        }
        @Override public int chooseCard(List<Card> hand) { return choose.apply(hand); }
        @Override public Enemy chooseTarget(List<Enemy> enemies) { return target.apply(enemies); }
        @Override public int chooseOption(String title, List<String> options) { return QUIT; }
    }
}
