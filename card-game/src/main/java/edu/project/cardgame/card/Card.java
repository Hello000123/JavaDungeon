package edu.project.cardgame.card;

import edu.project.cardgame.character.Combatant;
import edu.project.cardgame.character.Enemy;
import edu.project.cardgame.character.Player;
import java.util.Objects;
import java.util.List;

/** Immutable card definition; each physical card is a separate object. */
public abstract class Card {
    private final String name;
    private final int cost;
    private final TargetType targetType;

    protected Card(String name, int cost, TargetType targetType) {
        this.name = Objects.requireNonNull(name, "name");
        this.targetType = Objects.requireNonNull(targetType, "targetType");
        if (name.isBlank() || cost < 0) {
            throw new IllegalArgumentException("A card needs a name and nonnegative cost.");
        }
        this.cost = cost;
    }

    public final String getName() { return name; }
    public final int getCost() { return cost; }
    public final TargetType getTargetType() { return targetType; }

    public final boolean canTarget(Player user, Combatant target) {
        return user != null && user.isAlive() && target != null && target.isAlive()
                && (targetType == TargetType.SELF ? target == user : target instanceof Enemy);
    }

    protected final void requireValidTarget(Player user, Combatant target) {
        if (!canTarget(user, target)) {
            throw new IllegalArgumentException("Invalid target for " + name + ".");
        }
    }

    /** BattleController validates, pays the cost, and discards; this applies only the effect. */
    public abstract void applyEffect(Player user, Combatant target);

    /** Battle resolution passes all living enemies for area attacks, one target otherwise. */
    public void applyToTargets(Player user, List<? extends Combatant> targets) {
        if (targets.size() != 1) { throw new IllegalArgumentException("This card needs one target."); }
        applyEffect(user, targets.get(0));
    }
    public abstract String getDescription();

    public abstract CardCategory getCategory();

    /** All effect parameters, in a fixed order; new card implementations must supply these. */
    protected abstract List<Integer> effectParameters();

    /** Value equality for display grouping only; physical Card identity remains unchanged. */
    public final Definition definition() {
        return new Definition(getClass().getName(), name, cost, targetType, getCategory(),
                getDescription(), effectParameters());
    }

    public record Definition(String implementation, String name, int cost, TargetType target,
                             CardCategory category, String description, List<Integer> parameters) {
        public Definition { parameters = List.copyOf(parameters); }
    }
}
