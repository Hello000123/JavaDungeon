package edu.project.cardgame.card;

import edu.project.cardgame.character.Combatant;
import edu.project.cardgame.character.Player;
import edu.project.cardgame.status.DoubleAttackEffect;

public final class DoubleAttackCard extends Card {
    public DoubleAttackCard(String name, int cost) { super(name, cost, TargetType.SELF); }

    @Override
    public void applyEffect(Player user, Combatant target) {
        requireValidTarget(user, target);
        user.addStatus(new DoubleAttackEffect());
    }

    @Override
    public String getDescription() { return "Double your next attack. Lasts until used this fight; does not stack."; }
    @Override public CardCategory getCategory() { return CardCategory.STATUS; }
    @Override protected java.util.List<Integer> effectParameters() { return java.util.List.of(); }
}
