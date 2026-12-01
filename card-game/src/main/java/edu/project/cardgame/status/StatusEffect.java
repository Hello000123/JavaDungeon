package edu.project.cardgame.status;

import edu.project.cardgame.character.Combatant;

/** Hooks let the combatant use effects without knowing their concrete types. */
public abstract class StatusEffect {
    public void onTurnStart(Combatant owner) { }
    public void onTurnEnd(Combatant owner) { }
    public int modifyAttackDamage(int damage) { return damage; }
    public void onAttackUsed() { }
    public abstract boolean isDebuff();
    public abstract boolean isExpired();
    public abstract String getDescription();
}
