package edu.project.cardgame.character;

import edu.project.cardgame.card.Deck;
import java.util.Objects;

public final class Player extends Combatant {
    private int maxMp;
    private int mp;
    private final Deck deck;

    public Player(String name, int maxHp, int maxMp, Deck deck) {
        super(name, maxHp);
        if (maxMp <= 0) {
            throw new IllegalArgumentException("Maximum MP must be positive.");
        }
        this.maxMp = maxMp;
        this.mp = maxMp;
        this.deck = Objects.requireNonNull(deck, "deck");
    }

    public int getMaxMp() { return maxMp; }
    public int getMp() { return mp; }
    public Deck getDeck() { return deck; }
    public void resetMana() { mp = maxMp; }

    public void increaseMaxMp(int amount) {
        if (amount <= 0) { throw new IllegalArgumentException("MP upgrade must be positive."); }
        maxMp = Math.addExact(maxMp, amount);
        mp += amount;
    }

    public void spendMana(int amount) {
        if (amount < 0 || amount > mp) {
            throw new IllegalArgumentException("MP cost must be between zero and current MP.");
        }
        mp -= amount;
    }
}
