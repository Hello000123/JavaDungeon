package edu.project.cardgame.card;

import edu.project.cardgame.character.Combatant;
import edu.project.cardgame.character.Player;

public final class BlockCard extends Card {
    private final int blockAmount;

    public BlockCard(String name, int cost, int blockAmount) {
        super(name, cost, TargetType.SELF);
        if (blockAmount < 0) {
            throw new IllegalArgumentException("Block must not be negative.");
        }
        this.blockAmount = blockAmount;
    }

    @Override
    public void applyEffect(Player user, Combatant target) {
        requireValidTarget(user, target);
        user.addBlock(blockAmount);
    }

    @Override
    public String getDescription() { return "Gain " + blockAmount + " block for this fight."; }
    @Override public CardCategory getCategory() { return CardCategory.DEFENCE; }
    @Override protected java.util.List<Integer> effectParameters() { return java.util.List.of(blockAmount); }
}
