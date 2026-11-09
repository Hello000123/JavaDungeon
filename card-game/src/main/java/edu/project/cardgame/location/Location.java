package edu.project.cardgame.location;

import edu.project.cardgame.character.Player;
import edu.project.cardgame.ui.GameView;
import java.util.Objects;

public abstract class Location {
    private final String name;
    private final RoomType type;

    protected Location(String name, RoomType type) {
        this.name = Objects.requireNonNull(name, "name");
        this.type = Objects.requireNonNull(type, "type");
        if (name.isBlank()) { throw new IllegalArgumentException("A room needs a name."); }
    }

    public final String getName() { return name; }
    public final RoomType getType() { return type; }
    public abstract RoomResult enter(Player player, GameView view);
}
