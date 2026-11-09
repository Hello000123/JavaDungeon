package edu.project.cardgame.card;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

public final class Deck {
    private final List<Card> ownedCards;
    private final List<Card> drawPile = new ArrayList<>();
    private final List<Card> hand = new ArrayList<>();
    private final List<Card> discardPile = new ArrayList<>();
    private final Random random;

    public Deck(List<Card> initialCards, Random random) {
        this.ownedCards = new ArrayList<>(List.copyOf(initialCards));
        this.random = Objects.requireNonNull(random, "random");
        Set<Card> identities = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Card card : ownedCards) {
            if (!identities.add(card)) {
                throw new IllegalArgumentException("Each physical card must be a separate object.");
            }
        }
    }

    public void startBattle() {
        drawPile.clear();
        hand.clear();
        discardPile.clear();
        drawPile.addAll(ownedCards);
        Collections.shuffle(drawPile, random);
    }

    public void draw(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("Draw count must not be negative.");
        }
        for (int i = 0; i < count; i++) {
            if (drawPile.isEmpty()) {
                reshuffleDiscard();
            }
            if (drawPile.isEmpty()) {
                break;
            }
            hand.add(drawPile.remove(drawPile.size() - 1));
        }
    }

    public List<Card> getHand() { return List.copyOf(hand); }
    public int getDrawPileSize() { return drawPile.size(); }
    public int getDiscardPileSize() { return discardPile.size(); }
    public int getOwnedCardCount() { return ownedCards.size(); }
    public List<Card> getOwnedCards() { return List.copyOf(ownedCards); }

    /** Add a reward between rooms; the next battle rebuilds the piles from this list. */
    public void addCard(Card card) {
        Objects.requireNonNull(card, "card");
        if (indexOfIdentity(ownedCards, card) >= 0) {
            throw new IllegalArgumentException("This physical card is already in the deck.");
        }
        ownedCards.add(card);
    }

    public boolean containsInHand(Card card) { return indexOfIdentity(hand, card) >= 0; }

    public void discard(Card card) {
        int index = indexOfIdentity(hand, card);
        if (index < 0) {
            throw new IllegalArgumentException("That card is not in the hand.");
        }
        discardPile.add(hand.remove(index));
    }

    public void discardHand() {
        discardPile.addAll(hand);
        hand.clear();
    }

    private void reshuffleDiscard() {
        drawPile.addAll(discardPile);
        discardPile.clear();
        Collections.shuffle(drawPile, random);
    }

    private static int indexOfIdentity(List<Card> cards, Card sought) {
        for (int i = 0; i < cards.size(); i++) {
            if (cards.get(i) == sought) {
                return i;
            }
        }
        return -1;
    }
}
