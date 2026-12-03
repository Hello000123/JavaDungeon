package edu.project.cardgame.location;

import edu.project.cardgame.card.Card;
import edu.project.cardgame.card.CardRewards;
import edu.project.cardgame.character.Player;
import edu.project.cardgame.ui.GameView;
import edu.project.cardgame.ui.Menus;
import java.util.List;
import java.util.Random;
import java.util.Objects;

public final class ChestRoom extends Location {
    private final Random random;

    public ChestRoom() {
        this(new Random());
    }

    public ChestRoom(Random random) {
        super("Chest room", RoomType.CHEST);
        this.random = Objects.requireNonNull(random, "random");
    }
    
    @Override
    public RoomResult enter(Player player, GameView view) {
        int category = Menus.choose(view, "CHEST - choose one reward category", List.of("HP/MP upgrade", "Rare card"));
        if (category == GameView.QUIT) { return RoomResult.QUIT; }
        if (category == 0) {
            int upgrade = Menus.choose(view, "CHEST UPGRADE", List.of("+10 maximum HP (also restore 10 HP)", "+1 maximum MP"));
            if (upgrade == GameView.QUIT) { return RoomResult.QUIT; }
            if (upgrade == 0) { player.increaseMaxHp(10); } else { player.increaseMaxMp(1); }
            view.showMessage("Upgrade applied. HP: " + player.getHp() + "/" + player.getMaxHp()
                    + ", maximum MP: " + player.getMaxMp());
        } else {
            List<Card> cards = CardRewards.rareChoices(random);
            int choice = Menus.choose(view, "CHEST RARE CARD", cards.stream().map(Menus::cardLabel).toList());
            if (choice == GameView.QUIT) { return RoomResult.QUIT; }
            player.getDeck().addCard(cards.get(choice));
            view.showMessage("Added " + cards.get(choice).getName() + " to your deck.");
        }
        return RoomResult.COMPLETED;
    }
}
