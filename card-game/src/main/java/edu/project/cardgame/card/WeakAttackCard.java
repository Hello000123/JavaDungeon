package edu.project.cardgame.card;

import edu.project.cardgame.character.Combatant;
import edu.project.cardgame.character.Player;
import edu.project.cardgame.status.WeakEffect;

public final class WeakAttackCard extends Card {
    public WeakAttackCard() { super("Crippling Jab", 0, TargetType.ENEMY); }

    @Override
    public void applyEffect(Player user, Combatant target) {
        requireValidTarget(user, target);
        target.takeDamage(user.consumeAttackDamage(3));
        if (target.isAlive()) { target.addStatus(new WeakEffect(2)); }
    }

    @Override public String getDescription() {
        return "Deal 3 damage. Enemy attacks deal 75% damage for 2 enemy turns (rounded down).";
    }
}
