package edu.project.cardgame.combat;

import edu.project.cardgame.card.Card;
import edu.project.cardgame.card.TargetType;
import edu.project.cardgame.character.Combatant;
import edu.project.cardgame.character.Enemy;
import edu.project.cardgame.character.Player;
import edu.project.cardgame.exception.InvalidActionException;
import edu.project.cardgame.ui.GameView;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

public final class BattleController {
    private static final int CARDS_PER_TURN = 5;
    private final Player player;
    private final List<Enemy> enemies;
    private final GameView view;
    private BattlePhase phase = BattlePhase.NOT_STARTED;
    private int round;

    public BattleController(Player player, List<Enemy> enemies, GameView view) {
        this.player = Objects.requireNonNull(player, "player");
        this.enemies = new ArrayList<>(List.copyOf(enemies));
        this.view = Objects.requireNonNull(view, "view");
        if (enemies.isEmpty() || new HashSet<>(enemies).size() != enemies.size()) {
            throw new IllegalArgumentException("An encounter needs distinct enemy objects.");
        }
    }

    public BattlePhase getPhase() { return phase; }
    public int getRound() { return round; }
    public List<Enemy> getEnemies() { return List.copyOf(enemies); }

    /** A controller runs one battle; create another controller for a later encounter. */
    public BattleResult run() {
        if (phase != BattlePhase.NOT_STARTED) {
            throw new IllegalStateException("This battle has already started.");
        }
        player.clearBattleState();
        for (Enemy enemy : enemies) {
            enemy.clearBattleState();
        }
        player.getDeck().startBattle();
        try {
            BattleResult result = checkResult();
            while (result == BattleResult.ONGOING) {
                startPlayerTurn();
                result = checkResult();
                while (phase == BattlePhase.PLAYER_TURN && result == BattleResult.ONGOING) {
                    view.showBattle(player, getEnemies());
                    List<Card> hand = player.getDeck().getHand();
                    int choice = view.chooseCard(hand);
                    if (choice == GameView.QUIT) {
                        return BattleResult.PLAYER_QUIT;
                    }
                    if (choice == GameView.END_TURN) {
                        endPlayerTurn();
                        break;
                    }
                    if (choice < 0 || choice >= hand.size()) {
                        view.showMessage("That card number is not in your hand.");
                        continue;
                    }
                    Card card = hand.get(choice);
                    // Avoid a target prompt for a card the player cannot afford.
                    if (card.getCost() > player.getMp()) {
                        view.showMessage("Not enough MP. Choose another card or end your turn.");
                        continue;
                    }
                    Combatant target = card.getTargetType() == TargetType.SELF ? player : null;
                    if (card.getTargetType() == TargetType.ENEMY) {
                        List<Enemy> livingEnemies = enemies.stream().filter(Enemy::isAlive).toList();
                        target = view.chooseTarget(livingEnemies);
                        if (target == null) {
                            view.showMessage("Target selection cancelled; no MP or card spent.");
                            continue;
                        }
                    }
                    try {
                        playCard(card, target);
                    } catch (InvalidActionException exception) {
                        view.showMessage(exception.getMessage());
                    }
                    result = checkResult();
                }
                if (phase == BattlePhase.ENEMY_TURN && result == BattleResult.ONGOING) {
                    if (!runEnemyTurns()) {
                        return BattleResult.PLAYER_QUIT;
                    }
                    result = checkResult();
                }
            }
            return result;
        } finally {
            phase = BattlePhase.FINISHED;
            player.getDeck().discardHand();
            player.clearBattleState();
            for (Enemy enemy : enemies) {
                enemy.clearBattleState();
            }
        }
    }

    public void playCard(Card card, Combatant target) throws InvalidActionException {
        // All expected validation failures happen before any mutation.
        if (phase != BattlePhase.PLAYER_TURN || checkResult() != BattleResult.ONGOING) {
            throw new InvalidActionException("Cards can only be played during an active player turn.");
        }
        if (card == null || !player.getDeck().containsInHand(card)) {
            throw new InvalidActionException("That card is not in your hand.");
        }
        if (card.getTargetType() == TargetType.ALL_ENEMIES && target != null) {
            throw new InvalidActionException("Area attacks automatically target all living enemies.");
        }
        List<? extends Combatant> targets = card.getTargetType() == TargetType.ALL_ENEMIES
                ? enemies.stream().filter(Enemy::isAlive).toList()
                : target == null ? List.of() : List.of(target);
        if (targets.isEmpty() || targets.stream().anyMatch(victim -> !card.canTarget(player, victim))) {
            throw new InvalidActionException("That is not a valid living target for this card.");
        }
        if (card.getTargetType() == TargetType.ENEMY
                && enemies.stream().noneMatch(enemy -> enemy == target)) {
            throw new InvalidActionException("That enemy is not in this battle.");
        }
        if (card.getCost() > player.getMp()) {
            throw new InvalidActionException("Not enough MP to play " + card.getName() + ".");
        }
        List<Integer> previousHp = targets.stream().map(Combatant::getHp).toList();
        List<Integer> previousBlock = targets.stream().map(Combatant::getBlock).toList();
        player.spendMana(card.getCost());
        card.applyToTargets(player, targets); // One cost and one effect dispatch, even for AOE.
        player.getDeck().discard(card);
        if (card.getTargetType() == TargetType.ENEMY || card.getTargetType() == TargetType.ALL_ENEMIES) {
            view.onPlayerAttack();
        }
        view.showMessage("Played " + card.getName() + ".");
        for (int i = 0; i < targets.size(); i++) {
            Combatant victim = targets.get(i);
            view.showMessage(victim.getName() + ": HP " + previousHp.get(i) + " -> " + victim.getHp()
                    + ", block " + previousBlock.get(i) + " -> " + victim.getBlock() + ".");
            if (!victim.getStatusDescriptions().isEmpty()) {
                view.showMessage(victim.getName() + " status: " + String.join("; ", victim.getStatusDescriptions()));
            }
            if (!victim.isAlive() && victim instanceof Enemy defeated) {
                view.showMessage(defeated.getName() + " was defeated!");
                spawnReplacements(defeated);
            }
        }
        if (checkResult() != BattleResult.ONGOING) {
            phase = BattlePhase.FINISHED;
        }
    }

    private void startPlayerTurn() {
        phase = BattlePhase.PLAYER_TURN;
        round++;
        player.onTurnStart();
        if (!player.isAlive()) {
            return;
        }
        player.resetMana();
        player.getDeck().draw(CARDS_PER_TURN);
        view.showMessage("\n=== Round " + round + ": your turn ===");
    }

    private void endPlayerTurn() {
        player.getDeck().discardHand();
        player.onTurnEnd();
        phase = BattlePhase.ENEMY_TURN;
    }

    /** Returns false if the view cancelled (was closed) during an enemy action. */
    private boolean runEnemyTurns() {
        view.showMessage("\n--- Enemy turn ---");
        // Enemies born during this phase act from the next enemy phase onward.
        for (Enemy enemy : getEnemies()) {
            if (checkResult() != BattleResult.ONGOING) {
                break;
            }
            if (!enemy.isAlive()) {
                continue;
            }
            int hpBeforeEffects = enemy.getHp();
            enemy.onTurnStart();
            if (enemy.getHp() < hpBeforeEffects) {
                view.showMessage(enemy.getName() + ": start-of-turn effects dealt "
                        + (hpBeforeEffects - enemy.getHp()) + " damage. HP " + hpBeforeEffects
                        + " -> " + enemy.getHp() + ".");
            }
            if (!enemy.isAlive()) {
                view.showMessage(enemy.getName() + " was defeated before it could act!");
                spawnReplacements(enemy);
            }
            if (checkResult() != BattleResult.ONGOING) {
                break;
            }
            if (!enemy.isAlive()) {
                continue;
            }
            String intent = enemy.getIntent();
            int oldHp = player.getHp();
            int oldBlock = player.getBlock();
            enemy.takeTurn(player); // Dynamic dispatch: Goblin and Guard differ.
            int hpLost = Math.max(0, oldHp - player.getHp());
            int blockLost = Math.max(0, oldBlock - player.getBlock());
            boolean attacked = hpLost > 0 || blockLost > 0
                    || intent.toLowerCase().contains("attack");
            view.showMessage(enemy.getName() + ": " + intent + ". Player HP " + oldHp
                    + " -> " + player.getHp() + ", block " + oldBlock + " -> " + player.getBlock() + ".");
            if (attacked) {
                view.onPlayerHurt();
            }
            if (!view.showEnemyAction(player, getEnemies(), enemy, intent, hpLost, blockLost, attacked)) {
                return false; // View closed during the animation: stop all remaining enemy actions.
            }
            enemy.onTurnEnd();
        }
        return true;
    }

    private void spawnReplacements(Enemy defeated) {
        List<Enemy> spawned = defeated.spawnOnDeath();
        if (!spawned.isEmpty()) {
            enemies.addAll(spawned);
            view.showMessage(defeated.getName() + " split into " + String.join(" and ",
                    spawned.stream().map(Enemy::getName).toList()) + ".");
        }
    }

    private BattleResult checkResult() {
        if (!player.isAlive()) {
            return BattleResult.PLAYER_LOST;
        }
        return enemies.stream().noneMatch(Enemy::isAlive)
                ? BattleResult.PLAYER_WON : BattleResult.ONGOING;
    }
}
