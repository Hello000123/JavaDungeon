package edu.project.cardgame.card;

import edu.project.cardgame.character.Combatant;
import edu.project.cardgame.character.Player;

public final class HealCard extends Card {
    private final int healAmount;

    public HealCard(String name, int cost, int healAmount) {
        super(name, cost, TargetType.SELF);
        if (healAmount < 0) { throw new IllegalArgumentException("Healing must not be negative."); }
        this.healAmount = healAmount;
    }

    @Override
    public void applyEffect(Player user, Combatant target) {
        requireValidTarget(user, target);
        user.heal(healAmount);
    }

    @Override
    public String getDescription() { return "Restore " + healAmount + " HP, up to maximum HP."; }
    @Override public CardCategory getCategory() { return CardCategory.HEALING; }
    @Override protected java.util.List<Integer> effectParameters() { return java.util.List.of(healAmount); }
}
