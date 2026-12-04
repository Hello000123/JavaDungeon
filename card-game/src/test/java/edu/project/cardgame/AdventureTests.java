package edu.project.cardgame;

import edu.project.cardgame.app.GameController;
import edu.project.cardgame.card.*;
import edu.project.cardgame.character.*;
import edu.project.cardgame.combat.*;
import edu.project.cardgame.exception.InvalidActionException;
import edu.project.cardgame.location.*;
import edu.project.cardgame.status.*;
import edu.project.cardgame.ui.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;

public final class AdventureTests {
    private static int passed;
    private AdventureTests() { }

    public static int runAll() {
        test("AOE hits all targets, respects block, and consumes Empower once", AdventureTests::areaDamage);
        test("AOE battle resolution charges once and never asks for a target", AdventureTests::areaBattle);
        test("Rejected AOE leaves MP, hand, enemies and Empower unchanged", AdventureTests::areaRejection);
        test("Standard reward pool contains exactly the requested four cards", AdventureTests::rewardPool);
        test("Reward adds a card permanently without applying its effect", AdventureTests::rewardAddition);
        test("Not choose, invalid choices and quitting have distinct behavior", AdventureTests::rewardSkip);
        test("Chest max HP upgrade raises cap and current HP", AdventureTests::chestHp);
        test("Chest max MP upgrade persists into future turns", AdventureTests::chestMp);
        test("Chest rewards lead directly to route selection", AdventureTests::chestRoute);
        test("Chest offers both exact rare cards", AdventureTests::chestCards);
        test("Quitting either chest menu grants nothing", AdventureTests::chestQuit);
        test("Rest restores ten HP without exceeding maximum", AdventureTests::rest);
        test("Rest leads directly to route selection", AdventureTests::restRoute);
        test("Goblin B's weakened intent matches actual damage to block", AdventureTests::goblinWeakBlock);
        test("Weak reduces attacks for exactly two enemy turns", AdventureTests::weakDuration);
        test("Weak duration stacks and defensive turns count", AdventureTests::weakRefresh);
        test("Boss intents and heavy attack follow Weak duration", AdventureTests::weakBoss);
        test("Hydra alternates multi-hit attacks and stacking fortification", AdventureTests::hydraPattern);
        test("Hydra loses one head per 40 HP of damage after block", AdventureTests::hydraHeads);
        test("Hydra rejects Poison and Weak while taking attack damage", AdventureTests::hydraImmunity);
        test("Slimes alternate heavy attacks and stack Weak duration", AdventureTests::slimeWeak);
        test("Lethal area damage spawns two fresh, targetable slimes", AdventureTests::slimeAreaSplit);
        test("Poison death splits before victory and children wait to act", AdventureTests::slimePoisonSplit);
        test("Room offers are two distinct types and never force boss", AdventureTests::roomOffers);
        test("Normal win completes a room; boss win completes the run", AdventureTests::roomOutcomes);
        test("No block or status carries to another room", AdventureTests::clearRoomState);
        test("Player can decline bosses beyond room three and later win", AdventureTests::openRoute);
        test("Skipping reward continues to room choice; quit stops there", AdventureTests::routeQuit);
        test("Defeat and battle quit never grant room rewards", AdventureTests::routeFailure);
        return passed;
    }

    private static void areaDamage() {
        Player p = player(List.of());
        Enemy a = new Goblin("A", 30, 1), b = new Goblin("B", 30, 1), c = new Goblin("C", 30, 1);
        a.addBlock(3); c.addBlock(20);
        p.addStatus(new DoubleAttackEffect());
        Card area = new AreaAttackCard("Whirlwind", 1, 5);
        area.applyToTargets(p, List.of(a, b, c));
        check(a.getHp() == 23 && b.getHp() == 20 && c.getHp() == 30 && c.getBlock() == 10,
                "All targets take the same doubled base damage before their own block");
        check(p.getStatusDescriptions().isEmpty(), "One buff consumption for the whole attack");
        new AttackCard("Strike", 1, 6).applyEffect(p, b);
        check(b.getHp() == 14, "Next attack is normal");
    }

    private static void areaBattle() {
        Card area = new AreaAttackCard("Firestorm", 2, 12);
        Player p = player(List.of(area));
        Enemy dead = new Goblin("Already dead", 1, 99); dead.takeDamage(1);
        List<Enemy> enemies = List.of(new Goblin("A", 12, 99), new Goblin("B", 12, 99), dead);
        View v = new View(); v.card = hand -> 0;
        v.target = living -> { throw new AssertionError("AOE should not ask for a target"); };
        check(new BattleController(p, enemies, v).run() == BattleResult.PLAYER_WON, "AOE kills remaining enemies together");
        check(p.getMp() == 1 && p.getHp() == 30 && p.getDeck().getDiscardPileSize() == 1,
                "One MP payment, one discard and no post-victory enemy action");
    }

    private static void areaRejection() {
        Card area = new AreaAttackCard("Expensive", 4, 12);
        Player p = player(List.of(area)); Enemy e = new Goblin("E", 30, 1);
        View v = new View(); BattleController battle = new BattleController(p, List.of(e), v);
        v.card = hand -> {
            p.addStatus(new DoubleAttackEffect());
            try { battle.playCard(area, null); throw new AssertionError("Expected rejection"); }
            catch (InvalidActionException expected) {
                check(p.getMp() == 3 && p.getDeck().containsInHand(area) && e.getHp() == 30
                        && p.getStatusDescriptions().size() == 1, "Unaffordable AOE is atomic");
            }
            return GameView.QUIT;
        };
        battle.run();
    }

    private static void rewardPool() {
        Set<String> seen = new HashSet<>();
        Random random = new Random(7);
        for (int i = 0; i < 100; i++) {
            List<Card> cards = CardRewards.standardChoices(random);
            check(cards.size() == 2 && !cards.get(0).getName().equals(cards.get(1).getName()), "Two different offers");
            for (Card card : cards) {
                seen.add(card.getName());
                Player p = player(List.of()); Enemy e = new Goblin("Target", 30, 1);
                switch (card.getName()) {
                    case "Whirlwind" -> { check(card.getCost() == 1, "1 MP AOE"); card.applyToTargets(p, List.of(e)); check(e.getHp() == 25, "5 damage"); }
                    case "Firestorm" -> { check(card.getCost() == 2, "2 MP AOE"); card.applyToTargets(p, List.of(e)); check(e.getHp() == 18, "12 damage"); }
                    case "Shield" -> { check(card.getCost() == 1, "1 MP shield"); card.applyEffect(p, p); check(p.getBlock() == 10, "10 block"); }
                    case "Fortress" -> { check(card.getCost() == 2, "2 MP fortress"); card.applyEffect(p, p); check(p.getBlock() == 25, "25 block"); }
                    default -> throw new AssertionError("Unexpected reward");
                }
            }
        }
        check(seen.size() == 4, "All four requested rewards are reachable");
    }

    private static void rewardAddition() {
        Player p = player(List.of(new AttackCard("Original", 1, 6))); p.takeDamage(10);
        View v = new View(); v.menu = (title, options) -> 0;
        check(CardRewards.offer(p, v, new Random(1)), "Take reward");
        check(p.getDeck().getOwnedCardCount() == 2 && p.getHp() == 20 && p.getBlock() == 0
                && p.getMp() == 3, "Only owned deck changes");
        Card reward = p.getDeck().getOwnedCards().get(1);
        p.getDeck().startBattle(); p.getDeck().draw(5);
        check(p.getDeck().containsInHand(reward), "New card is drawn next fight");
    }

    private static void rewardSkip() {
        Player p = player(List.of()); View v = new View();
        v.menu = (title, options) -> {
            check(options.size() == 3 && options.get(2).equals("Not choose"), "Exact three reward choices");
            return 2;
        };
        check(CardRewards.offer(p, v, new Random(2)) && p.getDeck().getOwnedCardCount() == 0, "Skip continues without card");
        int[] calls = {0}; v.menu = (title, options) -> calls[0]++ == 0 ? 99 : 1;
        check(CardRewards.offer(p, v, new Random(2)) && p.getDeck().getOwnedCardCount() == 1
                && calls[0] == 2, "Bad choice retries and grants only once");
        v.menu = (title, options) -> GameView.QUIT;
        check(!CardRewards.offer(p, v, new Random(2)) && p.getDeck().getOwnedCardCount() == 1, "Quit grants nothing");
    }

    private static void chestHp() {
        Player p = player(List.of()); p.takeDamage(15);
        check(new ChestRoom().enter(p, choices(0, 0)) == RoomResult.COMPLETED, "HP chest completed");
        check(p.getMaxHp() == 40 && p.getHp() == 25 && p.getMaxMp() == 3, "Max and current HP increase ten");
        p.clearBattleState(); p.onTurnStart();
        check(p.getMaxHp() == 40 && p.getHp() == 25, "Permanent upgrade survives room reset");
    }

    private static void chestMp() {
        Player p = player(List.of()); p.spendMana(2);
        new ChestRoom().enter(p, choices(0, 1));
        check(p.getMaxMp() == 4 && p.getMp() == 2, "Maximum MP and current MP gain one");
        p.clearBattleState(); p.resetMana();
        check(p.getMp() == 4, "Next turn restores upgraded MP");
    }

    private static void chestCards() {
        for (int choice = 0; choice < 2; choice++) {
            Player p = player(List.of());
            new ChestRoom().enter(p, choices(1, choice));
            Card card = p.getDeck().getOwnedCards().get(0);
            Enemy e = new Goblin("E", 30, 4); card.applyEffect(p, e);
            if (choice == 0) {
                check(card.getCost() == 2 && e.getHp() == 10, "Rare card is 2 MP for 20 damage");
            } else {
                check(card.getCost() == 0 && e.getHp() == 27 && e.getIntent().equals("Attack for 3"), "Rare jab costs zero, hits 3 and applies Weak");
            }
            check(p.getMaxHp() == 30 && p.getMaxMp() == 3, "Rare card does not also give a stat upgrade");
        }
    }

    private static void chestQuit() {
        for (View v : List.of(choices(GameView.QUIT), choices(0, GameView.QUIT), choices(1, GameView.QUIT))) {
            Player p = player(List.of());
            check(new ChestRoom().enter(p, v) == RoomResult.QUIT && p.getMaxHp() == 30
                    && p.getMaxMp() == 3 && p.getDeck().getOwnedCardCount() == 0, "No partial reward before final chest selection");
        }
    }

    private static void rest() {
        Player p = player(List.of()); p.takeDamage(15);
        check(new RestRoom().enter(p, new View()) == RoomResult.COMPLETED && p.getHp() == 25, "Rest heals ten");
        new RestRoom().enter(p, new View());
        check(p.getHp() == 30 && p.getMaxHp() == 30, "Rest respects cap and does not raise it");
    }

    private static void goblinWeakBlock() {
        RoomFactory rooms = new RoomFactory(new Random(42));
        Enemy goblin = java.util.stream.Stream.generate(() -> (CombatRoom) rooms.create(RoomType.NORMAL_ENEMY))
                .limit(20).flatMap(room -> room.getEnemies().stream())
                .filter(e -> e.getName().equals("Goblin B")).findFirst().orElseThrow();
        Player p = new Player("Player", 60, 3, new Deck(List.of(), new Random(1)));
        p.addBlock(6);
        check(goblin.getIntent().equals("Attack for 4"), "Goblin B starts at four damage");
        new WeakAttackCard().applyEffect(p, goblin);
        check(goblin.getIntent().equals("Attack for 3"), "Intent includes Weak before the attack");
        goblin.onTurnStart();
        goblin.takeTurn(p);
        goblin.onTurnEnd();
        check(p.getHp() == 60 && p.getBlock() == 3, "Three damage is absorbed by block");
        check(goblin.getStatusDescriptions().getFirst().contains("1 turn"), "Weak lasts one more turn");
    }

    private static void weakDuration() {
        Player p = new Player("Player", 100, 3, new Deck(List.of(), new Random(1)));
        Enemy e = new Goblin("E", 30, 7); e.addStatus(new WeakEffect(2));
        check(e.getIntent().equals("Attack for 5") && e.getIntent().equals("Attack for 5"), "Intent previews round down and do not consume Weak");
        for (int i = 0; i < 2; i++) { e.onTurnStart(); e.takeTurn(p); e.onTurnEnd(); }
        check(p.getHp() == 90 && e.getStatusDescriptions().isEmpty(), "Two attacks deal five each");
        e.onTurnStart(); e.takeTurn(p); e.onTurnEnd();
        check(p.getHp() == 83 && e.getIntent().equals("Attack for 7"), "Third turn restores full damage");
    }

    private static void weakRefresh() {
        Player p = player(List.of()); Enemy e = new Guard("Guard", 30, 8);
        Card jab = new WeakAttackCard(); jab.applyEffect(p, e);
        e.onTurnStart(); e.takeTurn(p); e.onTurnEnd();
        check(e.getStatusDescriptions().get(0).contains("1 turn"), "Defending counts as an enemy turn");
        jab.applyEffect(p, e);
        check(e.getStatusDescriptions().size() == 1 && e.getIntent().equals("Attack for 6")
                && e.getStatusDescriptions().get(0).contains("3 turn"), "One turn remaining plus two more");
    }

    private static void weakBoss() {
        Player p = player(List.of()); Enemy e = new Boss("Boss", 60, 6); e.addStatus(new WeakEffect(2));
        e.onTurnStart(); e.takeTurn(p); e.onTurnEnd();
        check(p.getHp() == 26, "First boss attack becomes four");
        e.onTurnStart(); e.takeTurn(p); e.onTurnEnd();
        check(e.getIntent().equals("Heavy attack for 12"), "Weak expires after second, defensive turn");
        e.addStatus(new WeakEffect(2));
        check(e.getIntent().equals("Heavy attack for 9"), "Fresh Weak also affects heavy attack preview");
        e.onTurnStart(); e.takeTurn(p); e.onTurnEnd();
        check(p.getHp() == 17, "Heavy attack deals nine");
    }

    private static void hydraPattern() {
        CombatRoom room = (CombatRoom) new RoomFactory(new Random(0)).create(RoomType.BOSS);
        Enemy hydra = room.getEnemies().get(0);
        Player p = new Player("Tester", 300, 3, new Deck(List.of(), new Random(1)));
        check(hydra instanceof Hydra && hydra.getHp() == 360, "Boss room contains the full-health Hydra");
        for (int bite : List.of(1, 4, 7)) {
            hydra.onTurnStart();
            p.addBlock(4);
            int hp = p.getHp();
            check(hydra.getIntent().contains(bite + " x 9"), "Intent shows per-head damage and hit count");
            hydra.takeTurn(p);
            check(p.getHp() == hp - bite * 9 + 4 && p.getBlock() == 0, "Nine bites consume block");
            hydra.onTurnStart();
            hp = p.getHp();
            check(hydra.getIntent().contains("20 block and +3 damage"), "Intent previews fortification");
            hydra.takeTurn(p);
            check(hydra.getBlock() == 20 && p.getHp() == hp, "Fortification grants block without attacking");
        }
    }

    private static void hydraHeads() {
        Hydra hydra = new Hydra();
        Player p = player(List.of());
        hydra.addBlock(20);
        hydra.takeDamage(59);
        check(hydra.getHp() == 321 && hydra.getIntent().contains("1 x 9"), "Block absorbs 20");
        hydra.takeDamage(1);
        check(hydra.getIntent().contains("1 x 8"), "First head drops at exactly 320 HP");
        hydra.takeDamage(1);
        hydra.takeTurn(p);
        check(p.getHp() == 22, "At 319 HP the Hydra hits eight times for one");
        hydra.takeDamage(318);
        hydra.takeTurn(p);
        check(hydra.getIntent().contains("4 x 1"), "Crossing multiple thresholds leaves one head at 1 HP");
    }

    private static void hydraImmunity() {
        Player p = player(List.of());
        Hydra hydra = new Hydra();
        new PoisonCard("Poison", 1, 3, 3).applyEffect(p, hydra);
        new WeakAttackCard().applyEffect(p, hydra);
        hydra.onTurnStart();
        check(hydra.getHp() == 357 && hydra.getStatusDescriptions().isEmpty(), "Jab hits, both debuffs rejected");
        hydra.takeTurn(p);
        check(p.getHp() == 21, "Immune bites deal full damage");
    }

    private static void slimeWeak() {
        Slime big = Slime.big();
        Player p = player(List.of());
        check(big.getIntent().contains("Attack for 4"), "Big slime opens with Weak");
        big.takeTurn(p);
        check(p.getHp() == 26 && big.getIntent().equals("Heavy attack for 7"), "Big slime signals heavy next");
        p.onTurnEnd();
        big.takeTurn(p);
        check(p.getHp() == 19 && p.getStatusDescriptions().getFirst().contains("1 turn")
                && big.getIntent().contains("Attack for 4"), "Heavy deals seven without adding Weak");
        big.takeDamage(25);
        List<Enemy> children = big.spawnOnDeath();
        for (Enemy small : children) {
            check(small.getIntent().contains("Attack for 2"), "Each child starts with Weak");
            small.takeTurn(p);
            check(small.getIntent().equals("Heavy attack for 4"), "Small heavy intent");
        }
        check(p.getHp() == 15 && p.getStatusDescriptions().size() == 1
                && p.getStatusDescriptions().getFirst().contains("3 turn"), "One remaining turn plus two small hits");
        children.getFirst().takeTurn(p);
        check(p.getHp() == 11 && children.getFirst().getIntent().contains("Attack for 2"), "Small heavy cycles back");
        for (int i = 0; i < 3; i++) {
            check(p.previewAttackDamage(8) == 6, "Weak applies a single reduction");
            p.onTurnEnd();
        }
        check(p.previewAttackDamage(8) == 8, "Weak expires after three player turns");
    }

    private static void slimeAreaSplit() {
        Slime big = Slime.big();
        Player p = player(List.of(new AreaAttackCard("Sweep", 0, 25), new AttackCard("Strike", 0, 10)));
        View v = new View();
        v.card = hand -> {
            if (hand.isEmpty()) { return GameView.END_TURN; }
            for (int i = 0; i < hand.size(); i++) {
                if (hand.get(i) instanceof AreaAttackCard) { return i; }
            }
            return 0;
        };
        v.target = enemies -> {
            check(enemies.size() == 2 && enemies.stream().allMatch(e -> e.getHp() == 10),
                    "Only the two undamaged children are targetable after the sweep");
            return enemies.get(0);
        };
        BattleController battle = new BattleController(p, List.of(big), v);
        check(battle.run() == BattleResult.PLAYER_WON && p.getHp() == 28, "One surviving child attacks");
        check(battle.getEnemies().size() == 3 && battle.getEnemies().stream().noneMatch(Enemy::isAlive),
                "Small slimes never split again");
    }

    private static void slimePoisonSplit() {
        Player p = player(List.of(new PoisonCard("Poison", 0, 25, 1)));
        View v = new View();
        int[] decisions = {0};
        v.card = hand -> switch (decisions[0]++) {
            case 0 -> 0;
            case 1, 2 -> GameView.END_TURN;
            default -> GameView.QUIT;
        };
        BattleController battle = new BattleController(p, List.of(Slime.big()), v);
        check(battle.run() == BattleResult.PLAYER_QUIT && battle.getRound() == 3, "Split prevents premature victory");
        check(p.getHp() == 26 && battle.getEnemies().size() == 3, "Two children act only in the next enemy phase");
    }

    private static void roomOffers() {
        RoomFactory factory = new RoomFactory(new Random(2)); Set<RoomType> seen = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            List<Location> options = factory.nextOptions();
            check(options.size() == 2 && options.get(0).getType() != options.get(1).getType(), "Two unique room types");
            check(options.stream().anyMatch(room -> room.getType() != RoomType.BOSS), "Boss is always avoidable");
            options.forEach(room -> seen.add(room.getType()));
        }
        check(seen.size() == 4, "All four room types can be offered");
        CombatRoom a = (CombatRoom) factory.create(RoomType.NORMAL_ENEMY);
        CombatRoom b = (CombatRoom) factory.create(RoomType.NORMAL_ENEMY);
        a.getEnemies().get(0).takeDamage(99);
        check(b.getEnemies().get(0).isAlive(), "Each room owns fresh enemies");
    }

    private static void roomOutcomes() {
        for (boolean boss : List.of(false, true)) {
            Player p = player(List.of(new AttackCard("Strike", 1, 6)));
            View v = new View(); v.card = hand -> 0;
            CombatRoom room = new CombatRoom("Room", List.of(new Goblin("E", 6, 99)), boss);
            check(room.enter(p, v) == (boss ? RoomResult.VICTORY : RoomResult.COMPLETED), "Only boss rooms return victory");
        }
    }

    private static void clearRoomState() {
        Player p = player(List.of()); p.addBlock(25); p.addStatus(new DoubleAttackEffect());
        View v = new View();
        v.card = hand -> {
            check(p.getBlock() == 0 && p.getStatusDescriptions().isEmpty(), "Old room effects removed before combat");
            p.addBlock(10); p.addStatus(new DoubleAttackEffect());
            return GameView.QUIT;
        };
        new CombatRoom("Room", List.of(new Goblin("E", 10, 1))).enter(p, v);
        check(p.getBlock() == 0 && p.getStatusDescriptions().isEmpty(), "Room exit never preserves block or buff");
    }

    private static void openRoute() {
        View v = autoView(); int[] declinedBoss = {0};
        v.menu = (title, options) -> {
            check(v.player.getBlock() == 0, "Block cleared at all between-room menus");
            if (title.startsWith("LEVEL REWARD")) {
                check(options.size() == 3 && options.get(2).equals("Not choose"), "Reward has exactly three choices");
                if (v.player.getDeck().getOwnedCardCount() < 16) {
                    for (int i = 0; i < 2; i++) { if (options.get(i).startsWith("Firestorm")) { return i; } }
                }
                return 2;
            }
            if (title.startsWith("NEXT ROOM")) {
                check(options.size() == 2 && !options.get(0).equals(options.get(1)), "Two room options");
                int boss = options.indexOf("Boss room");
                if (v.player.getMaxHp() >= 200 && boss >= 0) { return boss; }
                if (boss >= 0) { declinedBoss[0]++; }
                for (String wanted : List.of("Chest room", "Rest room", "Normal enemy")) {
                    if (options.contains(wanted)) { return options.indexOf(wanted); }
                }
                throw new AssertionError("No non-boss room offered");
            }
            if (title.equals("CHEST UPGRADE") && v.player.getMaxMp() < 8) { return 1; }
            if (title.startsWith("CHEST -") && v.player.getMaxMp() >= 8 && v.roomCount % 2 == 0) {
                return 1; // Take Crushing Blow to improve damage before facing the Hydra.
            }
            return 0;
        };
        check(new GameController(v, new Random(42)).start() == BattleResult.PLAYER_WON, "Chosen route can reach victory");
        check(v.roomCount > 3 && declinedBoss[0] > 0, "Player explicitly declined a boss and continued past room three");
        check(v.messages.stream().filter(s -> s.contains("VICTORY!")).count() == 1, "Only final boss produces victory");
        check(v.player.getDeck().getOwnedCardCount() > 12, "Selected cards persist through the route");
    }

    private static void restRoute() {
        View v = autoView();
        boolean[] choseRest = {false};
        v.menu = (title, options) -> {
            if (choseRest[0]) {
                check(title.startsWith("NEXT ROOM"), "First menu after resting must be route selection");
                return GameView.QUIT;
            }
            if (title.startsWith("LEVEL REWARD")) { return 2; }
            if (title.startsWith("NEXT ROOM")) {
                int rest = options.indexOf("Rest room");
                if (rest >= 0) { choseRest[0] = true; return rest; }
                return options.get(0).equals("Boss room") ? 1 : 0;
            }
            return 0;
        };
        check(new GameController(v, new Random(42)).start() == BattleResult.PLAYER_QUIT && choseRest[0],
                "Played through a rest room and quit at route selection");
    }

    private static void chestRoute() {
        for (int category : List.of(0, 1)) {
            View v = autoView();
            boolean[] claimed = {false};
            v.menu = (title, options) -> {
                if (claimed[0]) {
                    check(title.startsWith("NEXT ROOM"), "Chest claim must lead directly to route selection");
                    return GameView.QUIT;
                }
                if (title.startsWith("NEXT ROOM")) {
                    for (String wanted : List.of("Chest room", "Rest room", "Normal enemy")) {
                        if (options.contains(wanted)) { return options.indexOf(wanted); }
                    }
                }
                if (title.startsWith("CHEST -")) { return category; }
                if (title.startsWith("CHEST ")) { claimed[0] = true; return 1; }
                return 2; // Skip ordinary room rewards.
            };
            check(new GameController(v, new Random(42)).start() == BattleResult.PLAYER_QUIT && claimed[0],
                    "Reached and claimed the chest reward");
            check(v.player.getDeck().getOwnedCardCount() == 12 + category
                    && v.player.getMaxMp() == (category == 0 ? 4 : 3), "Exactly the chosen reward was granted");
        }
    }

    private static void routeQuit() {
        View v = autoView();
        v.menu = (title, options) -> title.startsWith("LEVEL REWARD") ? 2 : GameView.QUIT;
        check(new GameController(v, new Random(42)).start() == BattleResult.PLAYER_QUIT, "Quit at route selection");
        check(v.menuTitles.size() == 2 && v.menuTitles.get(1).startsWith("NEXT ROOM")
                && v.roomCount == 1 && v.player.getDeck().getOwnedCardCount() == 12, "Not choose skips reward but continues to next-room menu");
        View rewardQuit = autoView(); rewardQuit.menu = (title, options) -> GameView.QUIT;
        check(new GameController(rewardQuit, new Random(42)).start() == BattleResult.PLAYER_QUIT
                && rewardQuit.menuTitles.size() == 1, "Quit at reward does not open route menu");
    }

    private static void routeFailure() {
        View defeat = new View(); defeat.card = hand -> GameView.END_TURN;
        check(new GameController(defeat, new Random(42)).start() == BattleResult.PLAYER_LOST
                && defeat.menuTitles.isEmpty(), "Defeat grants no menu rewards");
        View quit = new View();
        check(new GameController(quit, new Random(42)).start() == BattleResult.PLAYER_QUIT
                && quit.menuTitles.isEmpty(), "Battle quit grants no reward");
    }

    private static View autoView() {
        View v = new View(); int[] calls = {0};
        v.card = hand -> {
            check(++calls[0] < 2000 && v.roomCount < 100, "Run must terminate");
            boolean buff = v.player.getStatusDescriptions().stream().anyMatch(s -> s.startsWith("Empower"));
            for (int i = 0; i < hand.size(); i++) {
                if (!buff && hand.get(i) instanceof DoubleAttackCard && hand.get(i).getCost() <= v.player.getMp()) { return i; }
            }
            for (Class<?> type : List.of(AreaAttackCard.class, AttackCard.class, WeakAttackCard.class, PoisonCard.class, BlockCard.class)) {
                for (int i = 0; i < hand.size(); i++) {
                    if (type.isInstance(hand.get(i)) && hand.get(i).getCost() <= v.player.getMp()) { return i; }
                }
            }
            return GameView.END_TURN;
        };
        return v;
    }

    private static View choices(int... sequence) {
        View v = new View(); int[] call = {0};
        v.menu = (title, options) -> {
            check(call[0] < sequence.length, "Unexpected extra menu");
            return sequence[call[0]++];
        };
        return v;
    }

    private static Player player(List<Card> cards) { return new Player("Player", 30, 3, new Deck(cards, new Random(1))); }
    private static void check(boolean ok, String message) { if (!ok) { throw new AssertionError(message); } }
    private static void test(String name, Runnable test) { test.run(); passed++; System.out.println("PASS " + name); }

    private static final class View implements GameView {
        private Player player;
        private int roomCount;
        private final List<String> messages = new ArrayList<>();
        private final List<String> menuTitles = new ArrayList<>();
        private Function<List<Card>, Integer> card = hand -> QUIT;
        private Function<List<Enemy>, Enemy> target = enemies -> enemies.get(0);
        private BiFunction<String, List<String>, Integer> menu = (title, options) -> QUIT;
        @Override public void showMessage(String text) {
            messages.add(text);
            if (text.startsWith("\n=== Room ")) { roomCount++; }
        }
        @Override public void showBattle(Player p, List<Enemy> enemies) { player = p; }
        @Override public int chooseCard(List<Card> hand) { return card.apply(hand); }
        @Override public Enemy chooseTarget(List<Enemy> enemies) { return target.apply(enemies); }
        @Override public int chooseOption(String title, List<String> options) {
            menuTitles.add(title);
            return menu.apply(title, options);
        }
    }
}
