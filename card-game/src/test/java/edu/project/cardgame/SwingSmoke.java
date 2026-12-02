package edu.project.cardgame;

import edu.project.cardgame.app.Main;
import edu.project.cardgame.card.AreaAttackCard;
import edu.project.cardgame.card.Deck;
import edu.project.cardgame.character.Goblin;
import edu.project.cardgame.character.Player;
import edu.project.cardgame.combat.BattleController;
import edu.project.cardgame.combat.BattleResult;
import edu.project.cardgame.ui.SwingView;
import java.awt.Component;
import java.awt.Container;
import java.awt.Frame;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import javax.swing.*;

/** Optional desktop test: uses the same Swing buttons and entry point as the packaged game. */
public final class SwingSmoke {
    private SwingSmoke() { }

    public static void main(String[] args) throws Exception {
        try {
            FutureTask<Void> run = background(() -> { Main.playSwing(new Random(42)); return null; });
            JButton strike = clickNamedCard("Strike");
            if (!strike.getText().contains("Deal 50 damage")) { throw new AssertionError("Missing visible Strike rules"); }
            clickNamed("cancel");
            waitForButton(b -> "card-0".equals(b.getName()) && b != strike);
            waitForText("MP 3/3");
            clickNamedCard("Defend");
            waitForText("Block 5");
            clickNamedCard("Strike");
            clickNamed("target-0");
            waitForText("Slime (small) A");
            clickNamedCard("Strike");
            clickNamed("target-0");
            clickNamed("end-turn");
            for (int turn = 0; !hasButton("option-0") && turn < 12; turn++) {
                JButton choice = waitForButton(b -> "option-0".equals(b.getName()) || isCard(b, "Strike")
                        || "end-turn".equals(b.getName()));
                if ("option-0".equals(choice.getName())) { break; }
                if (hasPlayableStrike()) {
                    clickNamedCard("Strike");
                    clickNamed("target-0");
                } else { clickNamed("end-turn"); }
            }
            waitForText("LEVEL REWARD");
            clickNamed("option-2");
            waitForText("Choose your route");
            waitForButton(b -> "option-1".equals(b.getName()));
            closeWindow();
            run.get(5, TimeUnit.SECONDS);

            SwingView view = onEdt(SwingView::new);
            Player p = new Player("Adventurer", 60, 3,
                    new Deck(List.of(new AreaAttackCard("Sweep", 1, 10)), new Random(1)));
            view.beginRoom(p, 1, "Test encounter");
            Goblin a = new Goblin("A", 10, 1);
            Goblin b = new Goblin("B", 10, 1);
            FutureTask<BattleResult> fight = background(() -> new BattleController(p, List.of(a, b), view).run());
            clickNamedCard("Sweep");
            if (fight.get(5, TimeUnit.SECONDS) != BattleResult.PLAYER_WON || a.isAlive() || b.isAlive()
                    || p.getMp() != 2) { throw new AssertionError("Area attack did not resolve once"); }
            var hydra = new edu.project.cardgame.character.Hydra();
            Player tester = new Player("Adventurer", 60, 3, new Deck(List.of(
                    new edu.project.cardgame.card.AttackCard("Strike", 0, 50)), new Random(2)));
            view.beginRoom(tester, 2, "Hydra");
            FutureTask<BattleResult> bossFight = background(() -> new BattleController(tester, List.of(hydra), view).run());
            clickNamedCard("Strike");
            JButton boss = waitForButton(bn -> "target-0".equals(bn.getName()));
            if (!boss.getIcon().toString().equals("9-headed Hydra")) { throw new AssertionError("Full Hydra portrait"); }
            clickNamed("target-0");
            waitForText("Attack for 3 x 8");
            boolean eightHeads = onEdt(() -> elements().stream().anyMatch(c -> c instanceof JLabel l
                    && l.getIcon() != null && l.getIcon().toString().equals("8-headed Hydra")));
            if (!eightHeads) { throw new AssertionError("Damaged Hydra portrait"); }
            closeWindow();
            if (bossFight.get(5, TimeUnit.SECONDS) != BattleResult.PLAYER_QUIT) { throw new AssertionError("Quit boss fight"); }
            SwingView restView = onEdt(SwingView::new);
            restView.beginRoom(p, 3, "Rest room");
            FutureTask<Boolean> rest = background(() -> restView.showRest(p, 0));
            click(button -> button.getText().equals("Continue"));
            if (!rest.get(5, TimeUnit.SECONDS)) { throw new AssertionError("Rest cancelled"); }
            FutureTask<Void> finish = background(() -> { restView.finish(BattleResult.PLAYER_WON); return null; });
            waitForText("The Hydra has fallen.");
            click(button -> button.getText().equals("Close"));
            finish.get(5, TimeUnit.SECONDS);
            System.out.println("PASS Swing card, cancel, target, split, end turn, reward, route, close, area attack, rest and victory");
        } finally { closeWindow(); }
    }

    private static boolean isCard(JButton b, String name) {
        return b.getName() != null && b.getName().startsWith("card-") && b.getText().contains(name);
    }

    private static boolean hasPlayableStrike() throws Exception {
        return onEdt(() -> elements().stream().anyMatch(c -> c instanceof JButton b && b.isEnabled() && isCard(b, "Strike")));
    }

    private static boolean hasButton(String name) throws Exception {
        return onEdt(() -> elements().stream().anyMatch(c -> name.equals(c.getName())));
    }

    private static JButton clickNamedCard(String name) throws Exception { return click(b -> isCard(b, name)); }
    private static void clickNamed(String name) throws Exception { click(b -> name.equals(b.getName())); }

    private static JButton click(Predicate<JButton> match) throws Exception {
        JButton button = waitForButton(match);
        onEdt(() -> { button.doClick(0); return null; });
        return button;
    }

    private static JButton waitForButton(Predicate<JButton> match) throws Exception {
        for (int i = 0; i < 250; i++) {
            JButton button = onEdt(() -> elements().stream().filter(JButton.class::isInstance)
                    .map(JButton.class::cast).filter(JButton::isEnabled).filter(match).findFirst().orElse(null));
            if (button != null) { return button; }
            Thread.sleep(20);
        }
        throw new AssertionError("Timed out waiting for a button");
    }

    private static void waitForText(String text) throws Exception {
        for (int i = 0; i < 250; i++) {
            if (onEdt(() -> elements().stream().anyMatch(c -> c instanceof JLabel label
                    && label.getText().contains(text)))) { return; }
            Thread.sleep(20);
        }
        throw new AssertionError("Missing label: " + text);
    }

    private static List<Component> elements() {
        List<Component> found = new ArrayList<>();
        for (Frame frame : Frame.getFrames()) {
            if (frame.isShowing() && frame.getTitle().equals("JavaDungeon")) { collect(frame, found); }
        }
        return found;
    }
    private static void collect(Component c, List<Component> found) {
        found.add(c);
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) { collect(child, found); }
        }
    }

    private static void closeWindow() throws Exception {
        onEdt(() -> {
            for (Frame frame : Frame.getFrames()) {
                if (frame.isDisplayable() && frame.getTitle().equals("JavaDungeon")) {
                    frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING));
                }
            }
            return null;
        });
    }

    private static <T> FutureTask<T> background(Callable<T> action) {
        FutureTask<T> task = new FutureTask<>(action);
        Thread thread = new Thread(task, "smoke-game");
        thread.setDaemon(true);
        thread.start();
        return task;
    }

    private static <T> T onEdt(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }
}
