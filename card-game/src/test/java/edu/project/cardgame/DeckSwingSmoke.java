package edu.project.cardgame;

import edu.project.cardgame.card.*;
import edu.project.cardgame.character.*;
import edu.project.cardgame.ui.SwingView;
import java.awt.*;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Optional real desktop smoke test; operates Swing controls on the EDT. */
public final class DeckSwingSmoke {
    private DeckSwingSmoke() { }
    public static void main(String[] args) throws Exception {
        try {
            SwingView view = edt(SwingView::new);
            List<Card> cards = List.of(new AttackCard("Strike", 1, 6), new AttackCard("Strike", 1, 6),
                    new BlockCard("Defend", 1, 5), new AreaAttackCard("Firestorm", 2, 12),
                    new WeakAttackCard(), new PoisonCard("Poison", 1, 3, 3));
            Player p = new Player("Adventurer", 60, 3, new Deck(cards, new Random(1)));
            p.getDeck().startBattle(); p.getDeck().draw(3);
            view.beginRoom(p, 1, "Deck inspection test");
            Goblin enemy = new Goblin("Enemy", 20, 4);
            view.showBattle(p, List.of(enemy));
            List<Card> hand = p.getDeck().getHand();
            int draw = p.getDeck().getDrawPileSize();
            FutureTask<Integer> choice = background(() -> view.chooseCard(hand));
            openDeck();
            check(label("deck-summary").contains("6 cards"), "Owned deck includes cards outside the hand");
            check(rows() == 5, "Duplicate copies grouped");
            select("deck-sort", DeckOverview.Sort.MP);
            select("deck-filter", CardCategory.ATTACK);
            check(rows() == 1 && label("deck-shown").contains("2 copies"), "Combined sort/filter");
            check(label("deck-summary").contains("6 cards"), "Statistics remain whole-deck");
            select("deck-filter", CardCategory.HEALING); check(rows() == 0, "Empty filter");
            click("deck-reset"); await(() -> rows() == 5);
            click("deck-refresh");
            if (args.length > 0) { capture(Path.of(args[0])); }
            closeDeck();
            check(!choice.isDone(), "Closing deck must not answer card prompt");
            check(p.getHp() == 60 && p.getMp() == 3 && p.getDeck().getHand().equals(hand)
                    && p.getDeck().getDrawPileSize() == draw && p.getDeck().getDiscardPileSize() == 0
                    && enemy.getHp() == 20, "Inspection leaves gameplay unchanged");
            click("card-0"); check(choice.get(5, TimeUnit.SECONDS) == 0, "Card prompt still works");
            FutureTask<Enemy> target = background(() -> view.chooseTarget(List.of(enemy)));
            await(() -> find(c -> "cancel".equals(c.getName())) != null);
            openDeck(); closeDeck(); check(!target.isDone(), "Target remains pending");
            click("cancel"); check(target.get(5, TimeUnit.SECONDS) == null, "Cancel still works");
            FutureTask<Integer> reward = background(() -> view.chooseOption("LEVEL REWARD", List.of("Take", "Skip")));
            await(() -> find(c -> c instanceof JLabel l && l.getText().equals("LEVEL REWARD")) != null);
            openDeck(); closeDeck(); check(!reward.isDone(), "Reward remains pending");
            click("option-0"); check(reward.get(5, TimeUnit.SECONDS) == 0, "Reward selection preserved");
            p.getDeck().addCard(new AttackCard("Strike", 1, 6));
            FutureTask<Integer> route = background(() -> view.chooseOption("NEXT ROOM", List.of("Chest room", "Boss room")));
            await(() -> find(c -> c instanceof JLabel l && l.getText().equals("Choose your route")) != null);
            openDeck(); check(label("deck-summary").contains("7 cards"), "Reopening includes rewards");
            select("deck-filter", CardCategory.ATTACK);
            check(label("deck-shown").contains("3 copies"), "Reward added to duplicate group");
            closeDeck(); check(!route.isDone(), "Route remains pending");
            Component previousDeck = edt(() -> find(c -> "view-deck".equals(c.getName())));
            click("option-1"); check(route.get(5, TimeUnit.SECONDS) == 1, "Route selection preserved");
            FutureTask<Integer> quit = background(() -> view.chooseOption("NEXT ROOM", List.of("Chest room")));
            await(() -> find(c -> "view-deck".equals(c.getName()) && c != previousDeck) != null);
            openDeck();
            edt(() -> { for (Frame frame : Frame.getFrames()) { frame.dispose(); } return null; });
            check(quit.get(5, TimeUnit.SECONDS) == -2, "Closing owner also completes pending prompt");
            System.out.println("PASS Swing deck grouping, filter/sort/reset/refresh, card/target/reward/route preservation, rewards and owner close");
        } finally {
            edt(() -> { for (Window window : Window.getWindows()) { window.dispose(); } return null; });
        }
    }
    private static void check(boolean condition, String message) { if (!condition) { throw new AssertionError(message); } }
    private static void openDeck() throws Exception { click("view-deck"); await(() -> find(c -> "deck-table".equals(c.getName())) != null); }
    private static void closeDeck() throws Exception {
        edt(() -> { for (Window window : Window.getWindows()) {
            if (window instanceof JDialog dialog && dialog.isShowing()) {
                dialog.dispatchEvent(new WindowEvent(dialog, WindowEvent.WINDOW_CLOSING));
            }
        } return null; });
        await(() -> find(c -> "deck-table".equals(c.getName())) == null);
    }
    private static String label(String name) throws Exception { return edt(() -> ((JLabel) find(c -> name.equals(c.getName()))).getText()); }
    private static int rows() throws Exception { return edt(() -> ((JTable) find(c -> "deck-table".equals(c.getName()))).getRowCount()); }
    private static void select(String name, Object value) throws Exception {
        edt(() -> { ((JComboBox<?>) find(c -> name.equals(c.getName()))).setSelectedItem(value); return null; });
    }
    private static void click(String name) throws Exception {
        await(() -> find(c -> name.equals(c.getName()) && c instanceof JButton b && b.isEnabled()) != null);
        // Modal setVisible runs a nested EDT event loop; do not wait for doClick to return.
        SwingUtilities.invokeLater(() -> ((JButton) find(c -> name.equals(c.getName()))).doClick(0));
    }
    private static void await(Callable<Boolean> condition) throws Exception {
        for (int i = 0; i < 250; i++) { if (edt(condition)) { return; } Thread.sleep(20); }
        throw new AssertionError("Timed out waiting for Swing state");
    }
    private static Component find(Predicate<Component> predicate) {
        List<Component> found = new ArrayList<>();
        for (Window window : Window.getWindows()) { if (window.isShowing()) { collect(window, found); } }
        return found.stream().filter(predicate).findFirst().orElse(null);
    }
    private static void collect(Component c, List<Component> found) {
        found.add(c); if (c instanceof Container container) { for (Component child : container.getComponents()) { collect(child, found); } }
    }
    private static void capture(Path path) throws Exception {
        edt(() -> {
            for (Window window : Window.getWindows()) {
                if (window instanceof JDialog dialog && dialog.isShowing()) {
                    BufferedImage image = new BufferedImage(dialog.getWidth(), dialog.getHeight(), BufferedImage.TYPE_INT_RGB);
                    Graphics2D graphics = image.createGraphics(); dialog.paint(graphics); graphics.dispose();
                    ImageIO.write(image, "png", path.toFile());
                }
            }
            return null;
        });
    }
    private static <T> FutureTask<T> background(Callable<T> action) {
        FutureTask<T> task = new FutureTask<>(action); Thread thread = new Thread(task, "deck-smoke-game");
        thread.setDaemon(true); thread.start(); return task;
    }
    private static <T> T edt(Callable<T> action) throws Exception {
        if (SwingUtilities.isEventDispatchThread()) { return action.call(); }
        FutureTask<T> task = new FutureTask<>(action); SwingUtilities.invokeAndWait(task); return task.get();
    }
}
