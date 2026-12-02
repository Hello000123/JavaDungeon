package edu.project.cardgame.card;

/** Exclusive primary categories: each physical card contributes exactly once. */
public enum CardCategory {
    ATTACK("Attack"), AREA_ATTACK("Area attack"), WEAK_ATTACK("Weak attack"),
    DEFENCE("Defence"), HEALING("Healing"), STATUS("Status");

    private final String label;
    CardCategory(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
