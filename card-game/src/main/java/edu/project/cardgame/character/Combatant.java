package edu.project.cardgame.character;

import edu.project.cardgame.status.StatusEffect;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Shared combat state. HP and block can only change through controlled methods. */
public abstract class Combatant {
    private final String name;
    private int maxHp;
    private int hp;
    private int block;
    private final List<StatusEffect> effects = new ArrayList<>();

    protected Combatant(String name, int maxHp) {
        this.name = Objects.requireNonNull(name, "name");
        if (name.isBlank() || maxHp <= 0) {
            throw new IllegalArgumentException("A combatant needs a name and positive HP.");
        }
        this.maxHp = maxHp;
        hp = maxHp;
    }

    public final String getName() { return name; }
    public final int getMaxHp() { return maxHp; }
    public final int getHp() { return hp; }
    public final int getBlock() { return block; }
    public final boolean isAlive() { return hp > 0; }

    /** Chest HP upgrade increases maximum HP and restores the same amount. */
    public final void increaseMaxHp(int amount) {
        if (amount <= 0) { throw new IllegalArgumentException("HP upgrade must be positive."); }
        maxHp = Math.addExact(maxHp, amount);
        heal(amount);
    }

    public final void takeDamage(int amount) {
        requireNonNegative(amount);
        int absorbed = Math.min(block, amount);
        block -= absorbed;
        takeDirectDamage(amount - absorbed);
    }

    public final void heal(int amount) {
        requireNonNegative(amount);
        hp += Math.min(amount, maxHp - hp);
    }

    public final void takeDirectDamage(int amount) {
        requireNonNegative(amount);
        int lost = Math.min(hp, amount);
        hp -= lost;
        if (lost > 0) { onHpLost(lost); }
    }

    protected void onHpLost(int amount) { }

    protected boolean acceptsStatus(StatusEffect effect) { return true; }

    /** Each effect controls how repeated applications combine. */
    public final void addStatus(StatusEffect effect) {
        Objects.requireNonNull(effect, "effect");
        if (effect.isExpired()) {
            throw new IllegalArgumentException("Cannot apply an expired effect.");
        }
        if (!acceptsStatus(effect)) { return; }
        for (int i = 0; i < effects.size(); i++) {
            StatusEffect existing = effects.get(i);
            if (existing.getClass() == effect.getClass()) {
                effects.set(i, existing.reapplied(effect));
                return;
            }
        }
        effects.add(effect);
    }

    public final List<String> getStatusDescriptions() {
        return effects.stream().map(StatusEffect::getDescription).toList();
    }

    /** Only real attacks call this; defending and poison never consume Empower. */
    public final int consumeAttackDamage(int baseDamage) {
        int damage = previewAttackDamage(baseDamage);
        for (StatusEffect effect : effects) {
            effect.onAttackUsed();
        }
        effects.removeIf(StatusEffect::isExpired);
        return damage;
    }

    /** Used by intent displays without consuming Empower or advancing effects. */
    public final int previewAttackDamage(int baseDamage) {
        requireNonNegative(baseDamage);
        int damage = baseDamage;
        for (StatusEffect effect : effects) {
            damage = effect.modifyAttackDamage(damage);
        }
        return damage;
    }

    public final void addBlock(int amount) {
        requireNonNegative(amount);
        block = Math.addExact(block, amount);
    }

    protected final void clearBlock() { block = 0; }

    public void onTurnStart() {
        for (StatusEffect effect : effects) {
            if (!isAlive()) { break; }
            effect.onTurnStart(this);
        }
        effects.removeIf(StatusEffect::isExpired);
    }

    /** Extension point for effects that resolve at turn end. */
    public void onTurnEnd() {
        for (StatusEffect effect : effects) { effect.onTurnEnd(this); }
        effects.removeIf(StatusEffect::isExpired);
    }

    public void clearBattleState() {
        block = 0;
        effects.clear();
    }

    private static void requireNonNegative(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Amount must not be negative.");
        }
    }
}
