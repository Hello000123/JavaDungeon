package edu.project.cardgame.card;

import edu.project.cardgame.character.Combatant;
import edu.project.cardgame.character.Player;
import java.util.List;

public final class AreaAttackCard extends Card {
    private final int damage;

    public AreaAttackCard(String name, int cost, int damage) {
        super(name, cost, TargetType.ALL_ENEMIES);
        if (damage < 0) { throw new IllegalArgumentException("Damage must not be negative."); }
        this.damage = damage;
    }

    @Override public void applyEffect(Player user, Combatant target) { applyToTargets(user, List.of(target)); }

    @Override
    public void applyToTargets(Player user, List<? extends Combatant> targets) {
        if (targets.isEmpty()) { throw new IllegalArgumentException("Area attacks need living enemies."); }
        for (Combatant target : targets) { requireValidTarget(user, target); }
        int amount = user.consumeAttackDamage(damage); // Empower applies once to the entire attack.
        for (Combatant target : targets) { target.takeDamage(amount); }
    }

    @Override public String getDescription() { return "Deal " + damage + " damage to ALL living enemies."; }
    @Override public CardCategory getCategory() { return CardCategory.AREA_ATTACK; }
    @Override protected java.util.List<Integer> effectParameters() { return java.util.List.of(damage); }
}
