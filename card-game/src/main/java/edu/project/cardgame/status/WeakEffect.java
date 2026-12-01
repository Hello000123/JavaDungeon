package edu.project.cardgame.status;

import edu.project.cardgame.character.Combatant;

/** Reapplications extend duration while the damage multiplier stays at 75%. */
public final class WeakEffect extends StatusEffect {
    @Override public boolean isDebuff() { return true; }

    private int remainingTurns;

    public WeakEffect(int duration) {
        if (duration <= 0) { throw new IllegalArgumentException("Weak duration must be positive."); }
        remainingTurns = duration;
    }

    @Override
    public StatusEffect reapplied(StatusEffect incoming) {
        return new WeakEffect(Math.addExact(remainingTurns, ((WeakEffect) incoming).remainingTurns));
    }

    @Override public int modifyAttackDamage(int damage) { return (int) ((long) damage * 3 / 4); }
    @Override public void onTurnEnd(Combatant owner) { if (remainingTurns > 0) { remainingTurns--; } }
    @Override public boolean isExpired() { return remainingTurns == 0; }
    @Override public String getDescription() { return "Weak: attacks deal 75%, " + remainingTurns + " turn(s)"; }
}
