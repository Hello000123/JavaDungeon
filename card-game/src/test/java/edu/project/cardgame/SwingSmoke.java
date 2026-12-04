package edu.project.cardgame;

import edu.project.cardgame.app.Main;
import edu.project.cardgame.card.AreaAttackCard;
import edu.project.cardgame.card.Deck;
import edu.project.cardgame.character.Goblin;
import edu.project.cardgame.character.Player;
import edu.project.cardgame.combat.BattleController;
import edu.project.cardgame.combat.BattleResult;
import edu.project.cardgame.ui.SwingView;
import edu.project.cardgame.history.*;
import java.awt.Component;
import java.awt.Container;
import java.awt.Frame;
import java.awt.Window;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CountDownLatch;
import java.util.function.Predicate;
import javax.swing.*;

/** Optional desktop test: uses the same Swing buttons and entry point as the packaged game. */
public final class SwingSmoke {
    private SwingSmoke() { }

    public static void main(String[] args) throws Exception {
        try {
            optionReadability();
            cardReadability();
            historyNavigation();
            replayAdventure();
            replayVictory();
            FutureTask<Void> run = background(() -> { Main.playSwing(new Random(42)); return null; });
            clickNamed("start-game");
            JButton strike = clickNamedCard("Strike");
            if (!strike.getText().contains("Deal 6 damage")) { throw new AssertionError("Missing visible Strike rules"); }
            clickNamed("cancel");
            waitForButton(b -> "card-0".equals(b.getName()) && b != strike);
            waitForText("MP 3/3");
            clickNamedCard("Defend");
            waitForText("Block 5");
            boolean sawSplit = false;
            for (int action = 0; action < 60; action++) {
                JButton choice = waitForButton(b -> "option-0".equals(b.getName()) || isCard(b, "Strike")
                        || "end-turn".equals(b.getName()));
                if ("option-0".equals(choice.getName())) { break; }
                sawSplit |= onEdt(() -> elements().stream().anyMatch(c -> c instanceof JLabel l
                        && l.getText().contains("Slime (small) A")));
                if (hasPlayableStrike()) {
                    clickAndWaitForSceneChange(b -> isCard(b, "Strike"));
                    clickAndWaitForSceneChange(b -> "target-0".equals(b.getName()));
                } else {
                    clickAndWaitForSceneChange(b -> "end-turn".equals(b.getName()));
                }
            }
            if (!sawSplit) { throw new AssertionError("Missing small slime after split"); }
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
                    new edu.project.cardgame.card.AttackCard("Strike", 1, 6)), new Random(2)));
            hydra.takeDamage(34); // One normal Strike now crosses the first 40-HP threshold.
            view.beginRoom(tester, 2, "Hydra");
            FutureTask<BattleResult> bossFight = background(() -> new BattleController(tester, List.of(hydra), view).run());
            clickNamedCard("Strike");
            JButton boss = waitForButton(bn -> "target-0".equals(bn.getName()));
            if (!boss.getIcon().toString().equals("9-headed Hydra")) { throw new AssertionError("Full Hydra portrait"); }
            clickNamed("target-0");
            waitForText("Attack for 1 x 8");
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

    private static void replayAdventure() throws Exception {
        FutureTask<Void> run = background(() -> { Main.playSwing(new Random(42)); return null; });
        clickNamed("start-game");
        for (int adventure = 0; adventure < 2; adventure++) {
            waitForText("HP 60/60");
            waitForText("MP 3/3");
            waitForText("Block 0");
            waitForText("Room 1");
            for (int turn = 0; turn < 100; turn++) {
                JButton action = waitForButton(b -> "end-turn".equals(b.getName())
                        || "play-again".equals(b.getName()));
                clickAndWaitForSceneChange(b -> b == action);
                if ("play-again".equals(action.getName())) { break; }
                if (turn == 99) { throw new AssertionError("Run did not end"); }
            }
        }
        waitForText("HP 60/60");
        clickNamed("history");
        waitForText("Completed runs, newest first");
        assertHistoryRows(2);
        clickNamed("history-back");
        closeWindow();
        run.get(5, TimeUnit.SECONDS);
        System.out.println("PASS repeated defeat replay resets stats and room, preserves history, and exits on close");
    }

    private static void replayVictory() throws Exception {
        SwingView view = onEdt(SwingView::new);
        Player player = new Player("Adventurer", 60, 3,
                new Deck(List.of(new AreaAttackCard("Sweep", 1, 10)), new Random(1)));
        view.beginRoom(player, 3, "Victory replay test");
        FutureTask<Boolean> victory = background(() -> view.finish(BattleResult.PLAYER_WON));
        waitForText("The Hydra has fallen.");
        clickNamed("play-again");
        if (!victory.get(5, TimeUnit.SECONDS)) { throw new AssertionError("Victory replay refused"); }
        view.beginRoom(player, 1, "New adventure");
        FutureTask<Boolean> defeat = background(() -> view.finish(BattleResult.PLAYER_LOST));
        waitForText("Your adventure has ended.");
        click(button -> button.getText().equals("Close"));
        if (defeat.get(5, TimeUnit.SECONDS)) { throw new AssertionError("Close requested replay"); }
        System.out.println("PASS victory replay and defeat Close choices");
    }

    private static void optionReadability() throws Exception {
        SwingView view = onEdt(SwingView::new);
        Player player = new Player("Adventurer", 60, 3,
                new Deck(List.of(new AreaAttackCard("Whirlwind", 1, 5)), new Random(1)));
        view.beginRoom(player, 1, "Normal enemy - Forest encounter");
        List<List<String>> menus = List.of(
                List.of("Fortress (2 MP): Gain 25 block for this fight.",
                        "Whirlwind (1 MP): Deal 5 damage to ALL living enemies.", "Not choose"),
                List.of("Poison (1 MP): Poison an enemy: 3 damage for 3 turns, ignores block. Reapply to refresh.",
                        "Empower (1 MP): Double your next attack. Lasts until used this fight; does not stack.",
                        "Heal (1 MP): Restore 8 HP.", "Not choose"),
                List.of("Normal enemy", "Boss room"),
                List.of("Increase maximum HP by 10", "Increase maximum MP by 1", "Rare card"));
        try {
            for (List<String> options : menus) {
                FutureTask<Integer> choice = background(() -> view.chooseOption("LEVEL REWARD - add one card to your deck", options));
                JButton first = waitForButton(b -> "option-0".equals(b.getName()));
                for (var size : List.of(new java.awt.Dimension(1080, 750), new java.awt.Dimension(840, 600))) {
                    onEdt(() -> {
                        JFrame frame = (JFrame) SwingUtilities.getWindowAncestor(first);
                        frame.setSize(size);
                        frame.validate();
                        assertUiText();
                        String previewDirectory = System.getProperty("cardgame.previews");
                        if (previewDirectory != null) {
                            var directory = java.nio.file.Path.of(previewDirectory);
                            java.nio.file.Files.createDirectories(directory);
                            var image = new java.awt.image.BufferedImage(frame.getWidth(), frame.getHeight(),
                                    java.awt.image.BufferedImage.TYPE_INT_RGB);
                            var graphics = image.createGraphics();
                            try { frame.printAll(graphics); } finally { graphics.dispose(); }
                            javax.imageio.ImageIO.write(image, "png", directory.resolve(
                                    "options-" + menus.indexOf(options) + "-" + size.width + ".png").toFile());
                        }
                        for (Component c : elements()) {
                            if (c instanceof JButton option && option.getName() != null
                                    && option.getName().startsWith("option-")) {
                                var html = (javax.swing.text.View) option.getClientProperty("html");
                                var insets = option.getInsets();
                                if (html.getPreferredSpan(javax.swing.text.View.X_AXIS) > option.getWidth() - insets.left - insets.right
                                        || html.getPreferredSpan(javax.swing.text.View.Y_AXIS) + option.getIcon().getIconHeight()
                                        + option.getIconTextGap() > option.getHeight() - insets.top - insets.bottom) {
                                    throw new AssertionError("Clipped reward text at " + size);
                                }
                                java.awt.Rectangle bounds = SwingUtilities.convertRectangle(option.getParent(), option.getBounds(), frame.getContentPane());
                                if (!frame.getContentPane().getBounds().contains(bounds)) {
                                    throw new AssertionError("Reward outside window at " + size);
                                }
                            }
                        }
                        return null;
                    });
                }
                clickNamed("option-0");
                choice.get(5, TimeUnit.SECONDS);
                onEdt(() -> { ((JFrame) SwingUtilities.getWindowAncestor(first)).getContentPane().removeAll(); return null; });
            }
            System.out.println("PASS Readable reward, chest and route options at default and minimum sizes");
        } finally { closeWindow(); }
    }

    private static void assertUiText() {
        for (Component c : elements()) {
            if (c instanceof JLabel || c instanceof AbstractButton || c instanceof JTable
                    || c instanceof javax.swing.table.JTableHeader || c instanceof JTextArea
                    || c instanceof JComboBox<?> || c instanceof JProgressBar) {
                if (c.getFont().getSize() < 14) { throw new AssertionError("Small UI font: " + c); }
                if (c instanceof JComponent jc && jc.getClientProperty("html") instanceof javax.swing.text.View html) {
                    assertReadable(html);
                }
            }
        }
    }

    private static void cardReadability() throws Exception {
        SwingView view = onEdt(SwingView::new);
        try {
            onEdt(() -> {
                var factory = SwingView.class.getDeclaredMethod("buildCardButton",
                        edu.project.cardgame.card.Card.class, boolean.class, boolean.class, Runnable.class);
                factory.setAccessible(true);
                for (boolean disabled : new boolean[] {false, true}) {
                    JButton card = (JButton) factory.invoke(view,
                            new edu.project.cardgame.card.PoisonCard("Poison", 1, 3, 3),
                            disabled, false, (Runnable) () -> { });
                    assertReadable((javax.swing.text.View) card.getClientProperty("html"));
                }
                return null;
            });
            List<edu.project.cardgame.card.Card> hand = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                hand.add(new edu.project.cardgame.card.PoisonCard("Poison", 1, 3, 3));
            }
            Player player = new Player("Adventurer", 60, 3, new Deck(hand, new Random(1)));
            view.beginRoom(player, 1, "Readability test");
            view.showBattle(player, List.of(new Goblin("Goblin", 10, 1)));
            FutureTask<Integer> choice = background(() -> view.chooseCard(hand));
            waitForButton(b -> "card-0".equals(b.getName()));
            for (var size : List.of(new java.awt.Dimension(1080, 750), new java.awt.Dimension(840, 600))) {
                onEdt(() -> {
                    JFrame frame = (JFrame) SwingUtilities.getWindowAncestor(
                            elements().stream().filter(c -> "card-0".equals(c.getName())).findFirst().orElseThrow());
                    frame.setSize(size);
                    frame.validate();
                    JButton first = (JButton) elements().stream()
                            .filter(c -> "card-0".equals(c.getName())).findFirst().orElseThrow();
                    JScrollPane scroll = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, first);
                    if (size.width == 1080 && scroll.getHorizontalScrollBar().isVisible()) {
                        throw new AssertionError("Unnecessary scrollbar when all five cards fit");
                    }
                    for (Component component : elements()) {
                        if (component instanceof JButton card && card.getName() != null
                                && card.getName().startsWith("card-")) {
                            if (card.getWidth() < card.getPreferredSize().width
                                    || card.getHeight() < card.getPreferredSize().height) {
                                throw new AssertionError("Clipped card at " + size + ": " + card.getSize());
                            }
                        }
                    }
                    return null;
                });
            }
            clickNamed("view-deck");
            waitForButton(b -> "deck-close".equals(b.getName()));
            clickNamed("deck-close");
            clickNamed("end-turn");
            choice.get(5, TimeUnit.SECONDS);
            System.out.println("PASS Readable card fonts and unclipped hands at default and minimum window sizes");
        } finally { closeWindow(); }
    }

    private static void assertReadable(javax.swing.text.View view) {
        if (view instanceof javax.swing.text.GlyphView glyph
                && glyph.getEndOffset() - glyph.getStartOffset() > 1
                && glyph.getFont().getSize() < 14) {
            throw new AssertionError("Card text must render at least 14px: " + glyph.getFont());
        }
        for (int i = 0; i < view.getViewCount(); i++) { assertReadable(view.getView(i)); }
    }

    private static void historyNavigation() throws Exception {
        var directory = java.nio.file.Files.createTempDirectory("javadungeon-swing-history-");
        var file = directory.resolve("runs.tsv");
        FileRunHistoryStore store = new FileRunHistoryStore(file);
        RunSummary old = new RunSummary(java.util.UUID.randomUUID(), java.time.Instant.now().minusSeconds(60),
                RunSummary.Outcome.DEFEAT, 0, 0, 12);
        store.append(old);
        CountDownLatch release = new CountDownLatch(1);
        RunHistoryStore slow = new RunHistoryStore() {
            @Override public HistorySnapshot load() throws java.io.IOException {
                if (SwingUtilities.isEventDispatchThread()) { throw new AssertionError("EDT read"); }
                try {
                    if (!release.await(5, TimeUnit.SECONDS)) { throw new java.io.IOException("Test timeout"); }
                } catch (InterruptedException ex) { Thread.currentThread().interrupt(); throw new java.io.IOException(ex); }
                return store.load();
            }
            @Override public void append(RunSummary run) throws java.io.IOException {
                if (SwingUtilities.isEventDispatchThread()) { throw new AssertionError("EDT write"); }
                store.append(run);
            }
        };
        try (RunHistory history = new RunHistory(slow)) {
            SwingView view = onEdt(() -> new SwingView(history));
            Player p = new Player("Adventurer", 60, 3, new Deck(List.of(
                    new edu.project.cardgame.card.AttackCard("Strike", 1, 6)), new Random(1)));
            view.beginRoom(p, 1, "History navigation test");
            Goblin target = new Goblin("Target", 10, 1);
            view.showBattle(p, List.of(target));
            FutureTask<Integer> card = background(() -> view.chooseCard(p.getDeck().getOwnedCards()));
            clickNamed("history");
            waitForText("Loading history");
            clickNamed("history-back"); // Still responsive while disk I/O is blocked.
            if (card.isDone()) { throw new AssertionError("History consumed the game prompt"); }
            release.countDown();
            clickNamed("history");
            waitForText("Completed runs, newest first");
            assertHistoryRows(1);
            clickNamed("history-back");
            clickNamedCard("Strike");
            if (card.get(3, TimeUnit.SECONDS) != 0) { throw new AssertionError("Card prompt changed"); }
            FutureTask<edu.project.cardgame.character.Enemy> aim = background(() -> view.chooseTarget(List.of(target)));
            clickNamed("history");
            waitForText("Completed runs, newest first");
            onEdt(() -> {
                for (Window window : Window.getWindows()) {
                    if (window instanceof JDialog dialog && dialog.isShowing()) { dialog.dispose(); }
                }
                return null;
            });
            if (aim.isDone()) { throw new AssertionError("Closing history cancelled targeting"); }
            clickNamed("target-0");
            if (aim.get(3, TimeUnit.SECONDS) != target) { throw new AssertionError("Target prompt changed"); }
            history.record(new RunSummary(java.util.UUID.randomUUID(), java.time.Instant.now(),
                    RunSummary.Outcome.VICTORY, 2, 60, 12));
            FutureTask<Void> finish = background(() -> { view.finish(BattleResult.PLAYER_WON); return null; });
            waitForText("Run saved");
            clickNamed("history");
            waitForText("Completed runs, newest first");
            assertHistoryRows(2);
            clickNamed("history-back");
            click(button -> button.getText().equals("Close"));
            finish.get(3, TimeUnit.SECONDS);
        } finally {
            release.countDown();
            closeWindow();
            java.nio.file.Files.deleteIfExists(file);
            java.nio.file.Files.deleteIfExists(directory);
        }
        System.out.println("PASS Swing history loading, return, targeting, persisted rows and end-screen navigation");
    }

    private static void assertHistoryRows(int expected) throws Exception {
        boolean correct = onEdt(() -> elements().stream().filter(JTable.class::isInstance)
                .map(JTable.class::cast).anyMatch(table -> table.getRowCount() == expected && !table.isCellEditable(0, 0)));
        if (!correct) { throw new AssertionError("Missing read-only history rows: " + expected); }
    }

    private static boolean isCard(JButton b, String name) {
        return b.getName() != null && b.getName().startsWith("card-") && b.getText().contains(name);
    }

    private static boolean hasPlayableStrike() throws Exception {
        return onEdt(() -> elements().stream().anyMatch(c -> c instanceof JButton b && b.isEnabled() && isCard(b, "Strike")));
    }

    // The controller redraws asynchronously after a choice. The old buttons can
    // remain enabled briefly, even though their prompt is already complete.
    private static void clickAndWaitForSceneChange(Predicate<JButton> match) throws Exception {
        JButton clicked = click(match);
        for (int i = 0; i < 250; i++) {
            if (!onEdt(clicked::isShowing)) { return; }
            Thread.sleep(20);
        }
        throw new AssertionError("Scene did not change after clicking " + clicked.getName());
    }

    private static JButton clickNamedCard(String name) throws Exception { return click(b -> isCard(b, name)); }
    private static void clickNamed(String name) throws Exception { click(b -> name.equals(b.getName())); }

    private static JButton click(Predicate<JButton> match) throws Exception {
        JButton button = waitForButton(match);
        onEdt(() -> {
            if ("history".equals(button.getName()) || "view-deck".equals(button.getName())) { SwingUtilities.invokeLater(() -> button.doClick(0)); }
            else { button.doClick(0); }
            return null;
        });
        return button;
    }

    private static JButton waitForButton(Predicate<JButton> match) throws Exception {
        for (int i = 0; i < 250; i++) {
            JButton button = onEdt(() -> elements().stream().filter(JButton.class::isInstance)
                    .map(JButton.class::cast).filter(JButton::isEnabled).filter(match).findFirst().orElse(null));
            if (button != null) { onEdt(() -> { assertUiText(); return null; }); return button; }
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
        for (Window window : Window.getWindows()) {
            if (window.isShowing() && (window instanceof JFrame frame && frame.getTitle().equals("JavaDungeon")
                    || window instanceof JDialog dialog && (dialog.getTitle().equals("Run history") || dialog.getTitle().equals("Whole deck")))) {
                collect(window, found);
            }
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
