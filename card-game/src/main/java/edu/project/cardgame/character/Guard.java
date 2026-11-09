package edu.project.cardgame.character;

public final class Guard extends Enemy {
    private static final int BLOCK_AMOUNT = 6;
    private int turnCount;

    public Guard(String name, int maxHp, int baseDamage) {
        super(name, maxHp, baseDamage);
    }

    @Override
    public void takeTurn(Player target) {
        if (!isAlive() || !target.isAlive()) {
            return;
        }
        if (turnCount % 2 == 0) {
            addBlock(BLOCK_AMOUNT);
        } else {
            attack(target);
        }
        turnCount++;
    }

    @Override
    public String getIntent() {
        return turnCount % 2 == 0 ? "Gain " + BLOCK_AMOUNT + " block"
                : "Attack for " + previewAttackDamage(getBaseDamage());
    }

    @Override
    public void clearBattleState() {
        super.clearBattleState();
        turnCount = 0;
    }
}
