package edu.project.cardgame.character;

import java.util.List;

public abstract class Enemy extends Combatant {
    private final int baseDamage;

    protected Enemy(String name, int maxHp, int baseDamage) {
        super(name, maxHp);
        if (baseDamage < 0) {
            throw new IllegalArgumentException("Damage must not be negative.");
        }
        this.baseDamage = baseDamage;
    }

    protected final int getBaseDamage() { return baseDamage; }

    protected final void attack(Player target) {
        if (isAlive() && target.isAlive()) {
            target.takeDamage(consumeAttackDamage(baseDamage));
        }
    }

    @Override
    public void onTurnStart() {
        clearBlock();
        super.onTurnStart();
    }

    public abstract void takeTurn(Player target);
    public abstract String getIntent();
    public List<Enemy> spawnOnDeath() { return List.of(); }
}
