package edu.project.cardgame.ui;

import edu.project.cardgame.card.Card;
import java.util.List;

/** Validate choices even for a non-console GameView implementation. */
public final class Menus {
    private Menus() { }

    public static int choose(GameView view, String title, List<String> options) {
        List<String> snapshot = List.copyOf(options);
        if (snapshot.isEmpty()) { throw new IllegalArgumentException("A menu needs options."); }
        while (true) {
            int choice = view.chooseOption(title, snapshot);
            if (choice == GameView.QUIT || (choice >= 0 && choice < snapshot.size())) { return choice; }
            view.showMessage("Please choose one of the displayed options.");
        }
    }

    public static String cardLabel(Card card) {
        return card.getName() + " (" + card.getCost() + " MP): " + card.getDescription();
    }
}
