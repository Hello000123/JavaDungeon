package edu.project.cardgame;

import edu.project.cardgame.card.*;
import edu.project.cardgame.character.*;
import edu.project.cardgame.combat.*;
import edu.project.cardgame.exception.InvalidActionException;
import edu.project.cardgame.status.*;
import edu.project.cardgame.ui.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Function;

public final class RewardStatusTests {
    private RewardStatusTests() { }

    public static int runAll() throws Exception {
        test("Empower survives turns and doubles exactly one attack", RewardStatusTests::empower);
        test("Empower refreshes, ignores poison/block, and consumes on blocked attacks", RewardStatusTests::empowerInteractions);
        test("Rejected attacks preserve MP, hand and Empower", RewardStatusTests::rejectedAttack);
        test("Poison ticks three times, ignores block and expires", RewardStatusTests::poisonDuration);
        test("Poison refreshes without stacking; targets have independent effects", RewardStatusTests::poisonRefresh);
        test("Poison can win a fight before an enemy acts", RewardStatusTests::poisonVictory);
        test("Poison-killed enemies are skipped while other enemies act", RewardStatusTests::poisonSkip);
        test("Temporary effects clear when combat ends", RewardStatusTests::cleanup);
        return 8;
    }

    private static void empower() {
        Player p = player(List.of());
        Enemy e = new Goblin("Target", 100, 1);
        Card buff = new DoubleAttackCard("Empower", 1);
        Card strike = new AttackCard("Strike", 1, 6);
        buff.applyEffect(p, p);
        p.onTurnEnd(); p.onTurnStart();
        check(p.getStatusDescriptions().size() == 1, "Buff persists across turns");
        strike.applyEffect(p, e);
        check(e.getHp() == 88 && p.getStatusDescriptions().isEmpty(), "First attack doubled and buff consumed");
        strike.applyEffect(p, e);
        check(e.getHp() == 82, "Second attack has ordinary damage");
    }

    private static void empowerInteractions() {
        Player p = player(List.of());
        Enemy e = new Goblin("Target", 100, 1);
        Card buff = new DoubleAttackCard("Empower", 1);
        buff.applyEffect(p, p); buff.applyEffect(p, p);
        check(p.getStatusDescriptions().size() == 1, "Repeated buff does not stack");
        new BlockCard("Defend", 1, 5).applyEffect(p, p);
        new PoisonCard("Poison", 1, 3, 3).applyEffect(p, e);
        e.onTurnStart();
        check(e.getHp() == 97 && p.getStatusDescriptions().size() == 1, "Poison stays 3 damage and preserves buff");
        e.addBlock(20);
        new AttackCard("Strike", 1, 6).applyEffect(p, e);
        check(e.getBlock() == 8 && e.getHp() == 97 && p.getStatusDescriptions().isEmpty(),
                "Damage doubled before block; even fully blocked attack consumes buff");
    }

    private static void rejectedAttack() {
        Card strike = new AttackCard("Strike", 4, 6);
        Player p = player(List.of(strike));
        Enemy e = new Goblin("Target", 30, 1);
        Harness v = new Harness();
        BattleController battle = new BattleController(p, List.of(e), v);
        v.choose = hand -> {
            p.addStatus(new DoubleAttackEffect());
            try {
                battle.playCard(strike, e);
                throw new AssertionError("Expected insufficient MP rejection");
            } catch (InvalidActionException expected) {
                check(p.getMp() == 3 && p.getStatusDescriptions().size() == 1
                        && p.getDeck().containsInHand(strike) && e.getHp() == 30, "Rejected action cannot consume buff");
            }
            try {
                battle.playCard(strike, p);
                throw new AssertionError("Expected invalid target rejection");
            } catch (InvalidActionException expected) {
                check(p.getStatusDescriptions().size() == 1, "Bad target does not consume buff");
            }
            return GameView.QUIT;
        };
        battle.run();
    }

    private static void poisonDuration() {
        Enemy e = new Goblin("Target", 30, 1);
        e.addBlock(10);
        PoisonEffect effect = new PoisonEffect(3, 3);
        effect.onTurnStart(e);
        check(e.getHp() == 27 && e.getBlock() == 10, "Poison damage itself bypasses block");
        effect.onTurnStart(e); effect.onTurnStart(e); effect.onTurnStart(e);
        check(e.getHp() == 21 && effect.isExpired(), "Exactly three ticks, no fourth tick");
        e.addStatus(new PoisonEffect(3, 3));
        e.onTurnStart(); e.onTurnStart(); e.onTurnStart();
        check(e.getHp() == 12 && e.getStatusDescriptions().isEmpty(), "Combatant removes expired poison");
    }

    private static void poisonRefresh() {
        Player p = player(List.of());
        Enemy a = new Goblin("A", 30, 1), b = new Goblin("B", 30, 1);
        Card poison = new PoisonCard("Poison", 1, 3, 3);
        poison.applyEffect(p, a); poison.applyEffect(p, b);
        a.onTurnStart();
        check(b.getStatusDescriptions().get(0).contains("3 turn"), "Each target has its own duration");
        poison.applyEffect(p, a);
        check(a.getStatusDescriptions().size() == 1 && a.getStatusDescriptions().get(0).contains("3 turn"), "Refresh replaces duration");
        a.onTurnStart(); a.onTurnStart(); a.onTurnStart();
        check(a.getHp() == 18, "Refresh adds three new ticks, no stacked damage");
    }

    private static void poisonVictory() {
        Player p = player(List.of(new PoisonCard("Poison", 1, 3, 3)));
        Enemy e = new Goblin("Target", 3, 99);
        Harness v = new Harness();
        int[] choices = {0};
        v.choose = hand -> choices[0]++ == 0 ? 0 : GameView.END_TURN;
        check(new BattleController(p, List.of(e), v).run() == BattleResult.PLAYER_WON
                && p.getHp() == 30 && !e.isAlive(), "Lethal poison stops the enemy turn and wins");
        check(v.messages.stream().anyMatch(s -> s.contains("before it could act")), "Poison death is explained");
    }

    private static void poisonSkip() {
        Player p = player(List.of(new PoisonCard("Poison", 1, 3, 3)));
        Enemy a = new Goblin("A", 3, 99), b = new Goblin("B", 30, 2);
        Harness v = new Harness();
        int[] choices = {0};
        v.choose = hand -> switch (choices[0]++) {
            case 0 -> 0;
            case 1 -> GameView.END_TURN;
            default -> GameView.QUIT;
        };
        new BattleController(p, List.of(a, b), v).run();
        check(!a.isAlive() && b.isAlive() && p.getHp() == 28, "Only the surviving enemy attacks");
    }

    private static void cleanup() {
        Player p = player(List.of());
        Enemy e = new Goblin("Target", 30, 1);
        Harness v = new Harness();
        v.choose = hand -> {
            p.addStatus(new DoubleAttackEffect());
            e.addStatus(new PoisonEffect(3, 3));
            return GameView.QUIT;
        };
        new BattleController(p, List.of(e), v).run();
        check(p.getStatusDescriptions().isEmpty() && e.getStatusDescriptions().isEmpty(), "Effects cleared on battle exit");
    }

    private static Player player(List<Card> cards) {
        return new Player("Player", 30, 3, new Deck(cards, new Random(1)));
    }

    private static void check(boolean condition, String message) {
        if (!condition) { throw new AssertionError(message); }
    }

    private static void test(String name, Runnable test) {
        test.run();
        System.out.println("PASS " + name);
    }

    private static final class Harness implements GameView {
        private Function<List<Card>, Integer> choose = hand -> QUIT;
        private List<Enemy> enemies = List.of();
        private final List<String> messages = new ArrayList<>();
        @Override public void showMessage(String text) { messages.add(text); }
        @Override public void showBattle(Player p, List<Enemy> opponents) {
            if (enemies.isEmpty() || enemies.get(0) != opponents.get(0)) {
                check(p.getStatusDescriptions().isEmpty(), "No buff leaks into a new battle");
            }
            enemies = opponents;
        }
        @Override public int chooseCard(List<Card> hand) { return choose.apply(hand); }
        @Override public Enemy chooseTarget(List<Enemy> opponents) { return opponents.get(0); }
        @Override public int chooseOption(String title, List<String> options) { return QUIT; }
    }
}
