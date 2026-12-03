package edu.project.cardgame.ui;

import edu.project.cardgame.card.Card;
import edu.project.cardgame.character.Enemy;
import edu.project.cardgame.character.Player;
import java.util.List;

/** The battle model does not depend on console input/output. */
public interface GameView {
    int END_TURN = -1;
    int QUIT = -2;

    void showMessage(String text);
    default void beginRoom(Player player, int number, String name) {
        showMessage("\n=== Room " + number + ": " + name + " ===");
    }
    default boolean showRest(Player player, int healed) {
        showMessage("Rest restored " + healed + " HP. HP: " + player.getHp() + "/" + player.getMaxHp());
        return true;
    }
    void showBattle(Player player, List<Enemy> enemies);

    default void onPlayerAttack() { }
    default void onPlayerHurt() { }
    default void showEnemyAction(Player player, List<Enemy> enemies, Enemy actor, String intent,
                                 int hpLost, int blockLost, boolean attacked) { }

    /** Return a zero-based hand index, END_TURN, or QUIT. */
    int chooseCard(List<Card> hand);

    /** Return a supplied enemy, or null to cancel target selection. */
    Enemy chooseTarget(List<Enemy> enemies);

    /** Return a zero-based menu choice or QUIT. Display numbers start at one. */
    int chooseOption(String title, List<String> options);
}
