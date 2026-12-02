package edu.project.cardgame.card;

import edu.project.cardgame.character.Combatant;
import edu.project.cardgame.character.Player;

public final class AttackCard extends Card {
    private final int damage;

    public AttackCard(String name, int cost, int damage) {
        super(name, cost, TargetType.ENEMY);
        if (damage < 0) {
            throw new IllegalArgumentException("Damage must not be negative.");
        }
        this.damage = damage;
    }

    @Override
    public void applyEffect(Player user, Combatant target) {
        requireValidTarget(user, target);
        target.takeDamage(user.consumeAttackDamage(damage));
    }

    @Override
    public String getDescription() { return "Deal " + damage + " damage to one enemy."; }
    @Override public CardCategory getCategory() { return CardCategory.ATTACK; }
    @Override protected java.util.List<Integer> effectParameters() { return java.util.List.of(damage); }
}
