package edu.project.cardgame.status;

import edu.project.cardgame.character.Combatant;

/** Hooks let the combatant use effects without knowing their concrete types. */
public abstract class StatusEffect {
    public void onTurnStart(Combatant owner) { }
    public void onTurnEnd(Combatant owner) { }
    public int modifyAttackDamage(int damage) { return damage; }
    public void onAttackUsed() { }
    /** Called with a new effect of the same class. By default its duration refreshes. */
    public StatusEffect reapplied(StatusEffect incoming) { return incoming; }
    public abstract boolean isDebuff();
    public abstract boolean isExpired();
    public abstract String getDescription();
}
