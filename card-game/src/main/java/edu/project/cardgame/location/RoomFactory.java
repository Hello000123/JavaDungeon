package edu.project.cardgame.location;

import edu.project.cardgame.character.Hydra;
import edu.project.cardgame.character.Slime;
import edu.project.cardgame.character.Goblin;
import edu.project.cardgame.character.Guard;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;

public final class RoomFactory {
    private final Random random;
    public RoomFactory(Random random) { this.random = Objects.requireNonNull(random, "random"); }

    /** Two distinct room types. Therefore a boss is never the only alternative. */
    public List<Location> nextOptions() {
        List<RoomType> types = new ArrayList<>(List.of(RoomType.values()));
        Collections.shuffle(types, random);
        return List.of(create(types.get(0)), create(types.get(1)));
    }

    public Location create(RoomType type) {
        return switch (type) {
            case NORMAL_ENEMY -> random.nextBoolean()
                    ? new CombatRoom("Slime encounter", List.of(Slime.big()))
                    : new CombatRoom("Forest encounter", List.of(
                    new Goblin("Goblin A", 14, 4), new Goblin("Goblin B", 16, 4), new Guard("Guard", 24, 7)));
            case CHEST -> new ChestRoom(random);
            case REST -> new RestRoom();
            case BOSS -> new CombatRoom("Hydra", List.of(new Hydra()), true);
        };
    }
}
