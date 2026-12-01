package edu.project.cardgame.character;

import edu.project.cardgame.status.WeakEffect;
import java.util.List;

public final class Slime extends Enemy {
    private final boolean big;
    private boolean heavyAttack;

    private Slime(String name, boolean big) {
        super(name, big ? 25 : 10, big ? 4 : 2);
        this.big = big;
    }

    public static Slime big() {
        return new Slime("Slime (big)", true);
    }

    @Override
    public String getIntent() {
        if (heavyAttack) { return "Heavy attack for " + previewAttackDamage(heavyDamage()); }
        return "Attack for " + previewAttackDamage(getBaseDamage())
                + (big ? " and apply Weak for 2 turns" : " and apply Weak for 1 turn");
    }

    @Override
    public void takeTurn(Player target) {
        if (!isAlive() || !target.isAlive()) { return; }
        if (heavyAttack) {
            target.takeDamage(consumeAttackDamage(heavyDamage()));
        } else {
            attack(target);
            if (target.isAlive()) { target.addStatus(new WeakEffect(big ? 2 : 1)); }
        }
        heavyAttack = !heavyAttack;
    }

    private int heavyDamage() {
        return big ? 7 : 4;
    }

    @Override
    public List<Enemy> spawnOnDeath() {
        return big ? List.of(new Slime("Slime (small) A", false), new Slime("Slime (small) B", false))
                : List.of();
    }
}
