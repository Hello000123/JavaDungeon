package edu.project.cardgame.location;

import edu.project.cardgame.character.Enemy;
import edu.project.cardgame.character.Player;
import edu.project.cardgame.combat.BattleController;
import edu.project.cardgame.combat.BattleResult;
import edu.project.cardgame.ui.GameView;
import java.util.HashSet;
import java.util.List;

/** A named level owns an encounter and runs it with the existing player. */
public final class CombatRoom extends Location {
    private final List<Enemy> enemies;

    public CombatRoom(String name, List<Enemy> enemies) {
        this(name, enemies, false);
    }

    public CombatRoom(String name, List<Enemy> enemies, boolean bossRoom) {
        super(name, bossRoom ? RoomType.BOSS : RoomType.NORMAL_ENEMY);
        this.enemies = List.copyOf(enemies);
        if (enemies.isEmpty()
                || new HashSet<>(enemies).size() != enemies.size()) {
            throw new IllegalArgumentException("A room needs a name and distinct enemies.");
        }
    }

    public List<Enemy> getEnemies() { return enemies; }

    @Override
    public RoomResult enter(Player player, GameView view) {
        BattleController battle = new BattleController(player, enemies, view);
        BattleResult result = battle.run();
        view.showBattle(player, battle.getEnemies());
        return switch (result) {
            case PLAYER_WON -> getType() == RoomType.BOSS ? RoomResult.VICTORY : RoomResult.COMPLETED;
            case PLAYER_LOST -> RoomResult.DEFEAT;
            case PLAYER_QUIT -> RoomResult.QUIT;
            case ONGOING -> throw new IllegalStateException("Battle returned without finishing.");
        };
    }
}
