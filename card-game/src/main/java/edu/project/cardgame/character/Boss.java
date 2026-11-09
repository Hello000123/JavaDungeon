package edu.project.cardgame.character;

/** A predictable three-turn pattern: attack, defend, heavy attack. */
public final class Boss extends Enemy {
    private static final int BLOCK_AMOUNT = 8;
    private final int heavyDamage;
    private int patternStep;

    public Boss(String name, int maxHp, int baseDamage) {
        super(name, maxHp, baseDamage);
        heavyDamage = Math.multiplyExact(baseDamage, 2);
    }

    @Override
    public void takeTurn(Player target) {
        if (!isAlive() || !target.isAlive()) {
            return;
        }
        switch (patternStep) {
            case 0 -> attack(target);
            case 1 -> addBlock(BLOCK_AMOUNT);
            case 2 -> target.takeDamage(consumeAttackDamage(heavyDamage));
            default -> throw new IllegalStateException("Invalid boss pattern step.");
        }
        patternStep = (patternStep + 1) % 3;
    }

    @Override
    public String getIntent() {
        return switch (patternStep) {
            case 0 -> "Attack for " + previewAttackDamage(getBaseDamage());
            case 1 -> "Gain " + BLOCK_AMOUNT + " block";
            case 2 -> "Heavy attack for " + previewAttackDamage(heavyDamage);
            default -> throw new IllegalStateException("Invalid boss pattern step.");
        };
    }

    @Override
    public void clearBattleState() {
        super.clearBattleState();
        patternStep = 0;
    }
}
