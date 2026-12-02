package edu.project.cardgame.app;

import edu.project.cardgame.card.*;
import edu.project.cardgame.character.Player;
import edu.project.cardgame.combat.BattleResult;
import edu.project.cardgame.location.*;
import edu.project.cardgame.ui.GameView;
import edu.project.cardgame.ui.Menus;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;
import java.time.Instant;
import java.util.function.Consumer;
import edu.project.cardgame.history.RunSummary;

/** An open-ended route: the player wins only by choosing and defeating a boss. */
public final class GameController {
    // Temporary playtest override. Restore to 6 after testing.
    private static final int STARTING_STRIKE_DAMAGE = 50;
    private final GameView view;
    private final Random random;
    private final Consumer<RunSummary> completedRun;

    public GameController(GameView view, Random random) {
        this(view, random, run -> { });
    }

    public GameController(GameView view, Random random, Consumer<RunSummary> completedRun) {
        this.view = Objects.requireNonNull(view, "view");
        this.random = Objects.requireNonNull(random, "random");
        this.completedRun = Objects.requireNonNull(completedRun, "completedRun");
    }

    public BattleResult start() {
        UUID runId = UUID.randomUUID();
        List<Card> cards = new ArrayList<>();
        for (int i = 0; i < 6; i++) { cards.add(new AttackCard("Strike", 1, STARTING_STRIKE_DAMAGE)); }
        for (int i = 0; i < 4; i++) { cards.add(new BlockCard("Defend", 1, 5)); }
        cards.add(new DoubleAttackCard("Empower", 1));
        cards.add(new PoisonCard("Poison", 1, 3, 3));
        Player player = new Player("Adventurer", 60, 3, new Deck(cards, random));
        RoomFactory rooms = new RoomFactory(random);
        Location current = rooms.create(RoomType.NORMAL_ENEMY);
        int roomNumber = 1;

        view.showMessage("EE3206 - Choose Your Route");
        view.showMessage("Start with 60 HP, 3 MP per turn, and a 12-card deck.");
        view.showMessage("Only a normal combat victory offers an optional card. Each chest grants one reward.");
        view.showMessage("Chest rooms give upgrades or rare cards. Rest rooms heal 10 HP.");
        view.showMessage("Choose a boss room when ready. Defeating the boss is the only victory condition.");
        view.showMessage("Block and temporary effects clear between rooms. HP, max stats and owned cards persist.");
        view.showMessage("During combat: card number to play, 0 to end turn, q to quit.");
        while (true) {
            player.clearBattleState();
            view.beginRoom(player, roomNumber, current.getType().getLabel() + " - " + current.getName());
            RoomResult result;
            try {
                result = current.enter(player, view); // Polymorphic room behavior.
            } finally {
                player.clearBattleState(); // No block reward or status survives any room.
            }
            if (result == RoomResult.DEFEAT) {
                completedRun.accept(new RunSummary(runId, Instant.now(), RunSummary.Outcome.DEFEAT,
                        roomNumber - 1, player.getHp(), player.getDeck().getOwnedCardCount()));
                view.showMessage("\nDEFEAT in room " + roomNumber + ". Your HP reached zero.");
                return BattleResult.PLAYER_LOST;
            }
            if (result == RoomResult.QUIT) { return quit(); }
            if (result == RoomResult.VICTORY) {
                completedRun.accept(new RunSummary(runId, Instant.now(), RunSummary.Outcome.VICTORY,
                        roomNumber, player.getHp(), player.getDeck().getOwnedCardCount()));
                view.showMessage("\nVICTORY! You defeated the boss after " + roomNumber
                        + " rooms. HP remaining: " + player.getHp());
                return BattleResult.PLAYER_WON;
            }
            view.showMessage("\nROOM CLEARED! HP: " + player.getHp() + "/" + player.getMaxHp()
                    + ", max MP: " + player.getMaxMp() + ", deck: " + player.getDeck().getOwnedCardCount()
                    + " cards. Block: " + player.getBlock());
            if (current.getType() == RoomType.NORMAL_ENEMY && !CardRewards.offer(player, view, random)) { return quit(); }
            List<Location> choices = rooms.nextOptions();
            int choice = Menus.choose(view, "NEXT ROOM - choose your path",
                    choices.stream().map(room -> room.getType().getLabel()).toList());
            if (choice == GameView.QUIT) { return quit(); }
            current = choices.get(choice);
            roomNumber++;
        }
    }

    private BattleResult quit() {
        view.showMessage("\nRun ended. Goodbye!");
        return BattleResult.PLAYER_QUIT;
    }
}
