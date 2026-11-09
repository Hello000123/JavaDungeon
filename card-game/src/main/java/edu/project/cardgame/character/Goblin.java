package edu.project.cardgame.character;

public final class Goblin extends Enemy {
    public Goblin(String name, int maxHp, int baseDamage) {
        super(name, maxHp, baseDamage);
    }

    @Override
    public void takeTurn(Player target) { attack(target); }

    @Override
    public String getIntent() { return "Attack for " + previewAttackDamage(getBaseDamage()); }
}
