package edu.project.cardgame.character;

import edu.project.cardgame.status.WeakEffect;
import java.util.List;

public final class Slime extends Enemy {
    private final boolean big;

    private Slime(String name, boolean big) {
        super(name, big ? 25 : 10, big ? 7 : 3);
        this.big = big;
    }

    public static Slime big() {
        return new Slime("Slime (big)", true);
    }

    @Override
    public String getIntent() {
        return "Attack for " + previewAttackDamage(getBaseDamage()) + " and apply Weak for 2 turns";
    }

    @Override
    public void takeTurn(Player target) {
        if (!isAlive() || !target.isAlive()) { return; }
        attack(target);
        if (target.isAlive()) { target.addStatus(new WeakEffect(2)); }
    }

    @Override
    public List<Enemy> spawnOnDeath() {
        return big ? List.of(new Slime("Slime (small) A", false), new Slime("Slime (small) B", false))
                : List.of();
    }
}
