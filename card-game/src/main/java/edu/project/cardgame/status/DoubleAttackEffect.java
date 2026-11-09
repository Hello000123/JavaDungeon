package edu.project.cardgame.status;

public final class DoubleAttackEffect extends StatusEffect {
    private boolean consumed;

    @Override
    public int modifyAttackDamage(int damage) { return Math.multiplyExact(damage, 2); }

    @Override
    public void onAttackUsed() { consumed = true; }

    @Override
    public boolean isExpired() { return consumed; }

    @Override
    public String getDescription() { return "Empower: next attack x2"; }
}
