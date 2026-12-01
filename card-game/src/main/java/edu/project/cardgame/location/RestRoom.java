package edu.project.cardgame.location;

import edu.project.cardgame.character.Player;
import edu.project.cardgame.ui.GameView;

public final class RestRoom extends Location {
    public RestRoom() { super("Rest room", RoomType.REST); }

    @Override
    public RoomResult enter(Player player, GameView view) {
        int oldHp = player.getHp();
        player.heal(10);
        return view.showRest(player, player.getHp() - oldHp) ? RoomResult.COMPLETED : RoomResult.QUIT;
    }
}
