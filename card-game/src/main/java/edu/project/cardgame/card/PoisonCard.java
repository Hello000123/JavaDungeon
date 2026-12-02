package edu.project.cardgame.card;

import edu.project.cardgame.character.Combatant;
import edu.project.cardgame.character.Player;
import edu.project.cardgame.status.PoisonEffect;

public final class PoisonCard extends Card {
    private final int damagePerTurn;
    private final int duration;

    public PoisonCard(String name, int cost, int damagePerTurn, int duration) {
        super(name, cost, TargetType.ENEMY);
        if (damagePerTurn <= 0 || duration <= 0) {
            throw new IllegalArgumentException("Poison damage and duration must be positive.");
        }
        this.damagePerTurn = damagePerTurn;
        this.duration = duration;
    }

    @Override
    public void applyEffect(Player user, Combatant target) {
        requireValidTarget(user, target);
        target.addStatus(new PoisonEffect(damagePerTurn, duration));
    }

    @Override
    public String getDescription() {
        return "Poison an enemy: " + damagePerTurn + " damage for " + duration
                + " turns, ignores block. Reapply to refresh.";
    }
    @Override public CardCategory getCategory() { return CardCategory.STATUS; }
    @Override protected java.util.List<Integer> effectParameters() { return java.util.List.of(damagePerTurn, duration); }
}
