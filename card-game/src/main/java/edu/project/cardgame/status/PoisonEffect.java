package edu.project.cardgame.status;

import edu.project.cardgame.character.Combatant;

public final class PoisonEffect extends StatusEffect {
    @Override public boolean isDebuff() { return true; }

    private final int damagePerTurn;
    private int remainingTurns;

    public PoisonEffect(int damagePerTurn, int duration) {
        if (damagePerTurn <= 0 || duration <= 0) {
            throw new IllegalArgumentException("Poison damage and duration must be positive.");
        }
        this.damagePerTurn = damagePerTurn;
        remainingTurns = duration;
    }

    @Override
    public void onTurnStart(Combatant owner) {
        if (!isExpired()) {
            owner.takeDirectDamage(damagePerTurn);
            remainingTurns--;
        }
    }

    @Override
    public boolean isExpired() { return remainingTurns == 0; }

    @Override
    public String getDescription() {
        return "Poison: " + damagePerTurn + " damage, " + remainingTurns + " turn(s)";
    }
}
