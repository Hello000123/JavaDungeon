package edu.project.cardgame.card;

import edu.project.cardgame.character.Player;
import edu.project.cardgame.ui.GameView;
import edu.project.cardgame.ui.Menus;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class CardRewards {
    private CardRewards() { }

    public static List<Card> standardChoices(Random random) {
        List<Card> pool = new ArrayList<>(List.of(
                new AreaAttackCard("Whirlwind", 1, 5),
                new AreaAttackCard("Firestorm", 2, 12),
                new BlockCard("Shield", 1, 10),
                new BlockCard("Fortress", 2, 25),
                new AttackCard("Heavy Strike", 2, 15),
                new HealCard("Recovery", 1, 5),
                new PoisonCard("Venom", 1, 4, 3),
                new DoubleAttackCard("Power Surge", 1)
        ));
    
        Collections.shuffle(pool, random);
        return List.copyOf(pool.subList(0, 2));
    }

    public static List<Card> rareChoices() {
        List<Card> pool = new ArrayList<>(List.of(
                new AttackCard("Crushing Blow", 2, 20),
                new WeakAttackCard(),
                new HealCard("Divine Healing", 2, 15),
                new AreaAttackCard("Meteor Strike", 3, 25),
                new BlockCard("Iron Wall", 2, 35),
                new AttackCard("Assassinate", 3, 40),
                new PoisonCard("Deadly Venom", 2, 8, 4),
                new DoubleAttackCard("Battle Fury", 0),
                new HealCard("Life Blessing", 1, 10),
                new BlockCard("Guardian Shield", 1, 18)
        ));
    
        Collections.shuffle(pool);
        return List.copyOf(pool.subList(0, 3));
    }

    /** True means selected a card or intentionally skipped; false means quit. */
    public static boolean offer(Player player, GameView view, Random random) {
        List<Card> choices = standardChoices(random);
        int choice = Menus.choose(view, "LEVEL REWARD - add one card to your deck", List.of(
                Menus.cardLabel(choices.get(0)), Menus.cardLabel(choices.get(1)), "Not choose"));
        if (choice == GameView.QUIT) { return false; }
        if (choice == 2) {
            view.showMessage("No card chosen. Your deck is unchanged.");
        } else {
            player.getDeck().addCard(choices.get(choice));
            view.showMessage("Added " + choices.get(choice).getName() + " to your deck. It can be drawn next fight.");
        }
        return true;
    }
}
