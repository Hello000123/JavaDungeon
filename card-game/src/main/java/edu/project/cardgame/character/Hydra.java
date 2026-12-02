package edu.project.cardgame.character;

import edu.project.cardgame.status.StatusEffect;

public final class Hydra extends Enemy {
    private static final int HP_PER_HEAD = 50;
    private int heads = 9;
    private int damageTowardNextHead;
    private int bonusDamage;
    private boolean fortifying;

    public Hydra() {
        super("Hydra", 450, 3);
    }

    public int getHeadCount() { return heads; }

    @Override
    protected void onHpLost(int amount) {
        damageTowardNextHead += amount;
        heads = Math.max(isAlive() ? 1 : 0, heads - damageTowardNextHead / HP_PER_HEAD);
        damageTowardNextHead %= HP_PER_HEAD;
    }

    @Override
    protected boolean acceptsStatus(StatusEffect effect) {
        return !effect.isDebuff();
    }

    @Override
    public String getIntent() {
        String action = fortifying ? "Gain 20 block and +5 damage per head"
                : "Attack for " + previewAttackDamage(getBaseDamage() + bonusDamage) + " x " + heads;
        return action + " (immune to debuffs)";
    }

    @Override
    public void takeTurn(Player target) {
        if (!isAlive() || !target.isAlive()) { return; }
        if (fortifying) {
            addBlock(20);
            bonusDamage += 5;
        } else {
            int damage = consumeAttackDamage(getBaseDamage() + bonusDamage);
            for (int i = 0; i < heads && target.isAlive(); i++) {
                target.takeDamage(damage);
            }
        }
        fortifying = !fortifying;
    }
}
