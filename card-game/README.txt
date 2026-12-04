EE3206 - CHOOSE YOUR ROUTE CARD GAME

This version replaces the fixed three-level campaign with an open-ended route.
Start with a normal enemy fight. Only a normal combat victory offers an optional
card. Rest rooms heal you and chests grant one chosen reward (upgrade or rare
card). Both lead directly to the next choice of rooms.
There is no forced boss on room three and no fixed maximum number of rooms.
Defeat the Hydra to win. Delay the boss while you visit chests for permanent
HP/MP upgrades or rare cards, build your deck in normal fights, and heal at rest rooms.
Its attacks grow stronger every other turn, so taking off heads early matters.

RUN
Requires Java 21 or newer. Open a terminal in this card-game folder:
    java -jar build/card-game-adventure.jar

For reproducible shuffles, card offers and room offers:
    java -jar build/card-game-adventure.jar --seed 42

Use the new adventure JAR. Older card-game.jar, card-game-three-levels.jar and
card-game-rewards.jar files contain previous versions. You can run the new JAR
from any working directory by supplying its full quoted path. It has no external
runtime libraries or data files. Double-click the JAR to launch Swing if Java
21+ handles JAR files on your system. Add --console for the terminal version.

RUN HISTORY
After victory or defeat in Swing, click Play again for a fresh adventure in
the same window, or Close to exit. Completed runs remain in History.

Click History (Alt+H) during play or on the result screen. Back to game, Escape,
or closing the history dialog returns to the same prompt, including targeting.
The read-only table shows newest runs first: local completion time, victory or
defeat, rooms cleared, remaining HP, and total owned deck size (not hand size).
Console mode prints history after the run; --history prints it without playing:
    java -jar build/card-game-adventure.jar --history
Console timestamps are UTC.

Only victory or defeat creates a record. Cleared rooms include completed normal
fights, chest rewards, rests, and the defeated boss. A failed room is excluded;
death in the first room therefore records zero. Quit/EOF/window close/abandonment
creates no record, even after earlier rooms were cleared. This is not save/resume.

Storage is <user.home>/.javadungeon/run-history.tsv, normally
C:\Users\<you>\.javadungeon\run-history.tsv on Windows. The directory is created
on first save; launching from another folder uses the same history. Missing
history is empty. Malformed/unsupported rows are skipped with a notice; valid
records and existing file bytes are preserved. Read/write/lock failures produce
a warning rather than ending gameplay. A failed save remains visible only for
the current application session. Fix file/folder permissions before the next
run; there is no automatic retry or save/resume recovery. Back up the file if
manually repairing it. No user history is included in the source distribution.

All file I/O uses a single background worker. Swing shows Loading/Saving while
it works and remains responsive. Closing the application gives queued writes
up to two seconds to finish; forced termination or stalled storage may lose the
latest run. Further design and format details: ../design/RUN_HISTORY.txt.

BUILD AND TEST
Requires JDK 21 or newer. In PowerShell from this folder:
    .\build.ps1

If script policy prevents that command, use a one-process invocation:
    powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1

The script uses JAVA_HOME when it names a JDK, otherwise the JDK selected by
java on PATH. It clears generated class directories, compiles for Java 21 with
all compiler warnings treated as errors, runs all behavioral regression tests, and
creates build/card-game-adventure.jar. No third-party downloads are required.
Other packaged JARs are preserved. Close the adventure JAR before rebuilding it
on Windows. Use -SkipTests only if deliberately skipping validation.

IDE / OPTIONAL MAVEN BUILD
Open pom.xml as a Maven project in NetBeans, IntelliJ, or another Java IDE.
Select JDK 21 or newer and run edu.project.cardgame.app.Main.
Optional Maven commands (build plugins may download on first use):
    mvn package
    java -jar target/card-game-adventure.jar

The behavioral tests use a dependency-free Java main, not JUnit. Maven's default
runner does not execute them automatically. After a Maven build, run on Windows:
    java -cp "target/classes;target/test-classes" edu.project.cardgame.BattleTests
On macOS/Linux, replace the classpath semicolon with a colon.
The PowerShell build executes all suites automatically.

With a Windows desktop available, run the additional Swing interaction test
after building. It opens the game and clicks cards, targets and route controls:
    java -cp "build/card-game-adventure.jar;build/test-classes" edu.project.cardgame.SwingSmoke

SWING CONTROLS
Click a hand card. For a single-target card, click the intended enemy or Cancel.
Self and area cards take effect immediately. Each card displays its effect below its MP cost.
Click End turn to finish your turn. Click a route card to enter that room.

CONSOLE CONTROLS (--console)
During battle, select a card by its current number. Select an enemy when asked.
SELF and AOE cards need no target selection. Card numbers change after a play.
0 at the card prompt ends your turn; 0 at the target prompt cancels targeting.
Other menus use numbers starting at 1. q or end-of-input exits cleanly.
Invalid text, out-of-range numbers, or unaffordable plays spend nothing.

ROOM ROUTING
Each route menu offers TWO DISTINCT room types chosen randomly from:
1. Normal enemy: fight either two Goblins and a Guard or one big Slime (equal chances).
2. Chest room: choose a stat upgrade or a rare card (details below).
3. Rest room: restore 10 HP, capped at current maximum HP.
4. Boss room: fight the Hydra. Defeating it wins the run immediately.

All four types are eligible after the starting fight. An offered boss always has
another room alternative. A boss offer is not guaranteed on a particular room
number. You may decline any number of boss offers and continue exploring.
Each room is a fresh instance, with fresh enemies. Normal encounters currently
use fixed stats rather than increasing difficulty with room number.

The same Player and Deck persist throughout a run. Current HP, maximum HP,
maximum MP, and acquired cards persist. Block and all temporary status effects
clear between EVERY room, including chest and rest rooms. There is no opening
block reward or stored block carried into a later fight. Unused player block carries from turn to turn until damage consumes it or the
fight ends. Enemy block expires at the start of that enemy's next turn.

COMPLETED-ROOM CARD REWARD
After winning a normal fight, choose from:
    1. Card 1 (name, MP cost and effect shown)
    2. Card 2 (name, MP cost and effect shown)
    3. Not choose

The two cards are different types, randomly selected from this exact pool:
    Whirlwind  - 1 MP, deal 5 damage to ALL living enemies.
    Firestorm  - 2 MP, deal 12 damage to ALL living enemies.
    Shield     - 1 MP, gain 10 block.
    Fortress   - 2 MP, gain 25 block.

A selected card is permanently added to the run's deck, ready to draw in the
next fight. Its effect is NOT applied when selected, and selection costs no MP.
Not choose leaves the deck unchanged and proceeds to the room-choice menu.
Repeated copies of the same card type are allowed across different rewards;
each physical card is a distinct object. Quitting a reward menu ends the run.
There is no old immediate heal-10/block-10 reward. A defeated boss ends the game
with victory rather than opening further reward or route menus.

CHEST ROOM
First choose ONE category:
    1. HP/MP upgrade
    2. Rare card

For HP/MP, choose ONE:
    1. +10 maximum HP. Also restore 10 current HP, up to the new maximum.
    2. +1 maximum MP. Also increase current MP by 1; future turns refill to the
       new maximum. This upgrade is permanent for the current run.

For a rare card, choose ONE to add to your deck:
    1. Crushing Blow - 2 MP, deal 20 damage to one enemy.
    2. Crippling Jab - 0 MP, deal 3 damage to one enemy and apply Weak.

Weak makes the enemy's outgoing attacks deal 75% damage for TWO enemy turns,
rounded down to an integer (4 becomes 3; 7 becomes 5). Each application adds its full duration to any remaining Weak turns.
The damage multiplier stays at 75%. Each turn the affected character takes,
including a defensive turn, consumes one turn of Weak. Enemy
intent displays show the reduced damage. The Hydra is immune to debuffs.
Poison is direct status damage, so Weak does not reduce Poison ticks.
The Jab damage is an attack and can consume Empower. No Weak is added if the
Jab's damage kills the target.

A chest grants only the selected category/sub-option, not both categories.
Quitting either chest menu before the final selection grants nothing. After either
choice the next menu is route selection.

STARTING PLAYER, ENEMIES AND CARDS
Player: 60 maximum/current HP, 3 maximum/current MP.
Starting deck: 6 Strike, 4 Defend, 1 Empower and 1 Poison (12 cards total).
    Strike  - 1 MP, 6 damage to one enemy.
    Defend  - 1 MP, 5 block.
    Empower - 1 MP, double the next attack in this fight.
    Poison  - 1 MP, 3 direct damage at enemy turn start for 3 enemy turns.

Empower persists across turns until consumed. It doubles the entire AOE attack,
not just the first enemy hit. A single-target attack or Crippling Jab consumes
it once as well. Defending and applying Poison do not consume it. A fully blocked
attack still consumes it; a rejected or unaffordable action does not.
Reapplying Empower refreshes it rather than multiplying repeatedly.

Poison bypasses block, is not doubled by Empower, and can kill an enemy before
it acts. Reapplying refreshes its three-turn duration without stacking damage.
Each target owns its own effect. Buff/debuff descriptions appear in the display.

Normal fight:
    Goblin A: 14 HP, attacks for 4 each turn.
    Goblin B: 16 HP, attacks for 4 each turn.
    Guard: 24 HP; alternates gaining 6 block and attacking for 7.
Alternative normal fight:
    Slime (big): 25 HP. Alternates a 4-damage attack adding two turns of Weak
    and a 7-damage heavy attack. On death it splits into two 10 HP small Slimes.
    Each small Slime alternates a 2-damage attack adding one turn of Weak and
    a 4-damage heavy attack. Both sizes open with the Weak attack.
    Children are targetable immediately. An area attack hits only its original
    targets; children spawned by poison act starting with the next enemy phase.
Boss fight:
    Hydra: 360 HP, nine heads, immune to all debuffs including Weak and Poison.
    On odd turns each remaining head bites once, starting at 1 damage per hit.
    On even turns it gains 20 block and increases future bite damage by 3.
    Each 40 HP of damage permanently removes one head. Blocked damage does
    not count. At 320 HP it has eight heads; at 40 HP it has one.

TURN LOOP
At player turn start, unused block remains, status start hooks run, MP refills to its
current maximum, and up to 5 cards are drawn. Play cards while affordable, then
choose End Turn. Played cards and unused end-of-turn cards enter the discard
pile. When draw is empty, shuffle the discard pile back into draw. If both are
empty, drawing stops. Each new battle rebuilds its piles from the owned deck.

Each living enemy acts once in listed order. Poison resolves before its action.
Dead enemies cannot act or be targeted. AOE attacks hit all living enemies and
pay MP/discard once, with each enemy's block absorbing its own damage. Player
death or defeating the final enemy ends the fight immediately.

DESIGN AND CLASS MAP
All production sources: src/main/java/edu/project/cardgame/.
app/Main                  Entry point and optional --seed argument.
app/GameController        Room loop, persistent player, rewards, route selection.
history/RunSummary        Immutable validated completed run and victory/defeat enum.
history/HistorySnapshot   Immutable list plus user-visible storage notice.
history/RunHistoryStore   Polymorphic blocking load/append contract.
history/FileRunHistoryStore UTF-8 versioned rows, validation and append locking.
history/RunHistory        Serial background I/O and session-only failed saves.
location/Location         Abstract enter(Player, GameView) contract.
location/CombatRoom        Runs a battle; boss flag distinguishes final victory.
location/ChestRoom         Upgrade/rare-card menus and permanent reward.
location/RestRoom          Heal 10 HP.
location/RoomFactory       Fresh rooms and two distinct random route options.
location/RoomType          Normal enemy, chest, rest, boss categories.
location/RoomResult        Completed room, final victory, defeat, or quit.
character/Combatant        Private HP/block/effects; damage, healing, status hooks.
character/Player          MP, mutable upgradeable maximum MP, owned Deck.
character/Enemy           Abstract takeTurn/getIntent, shared attack helper.
character/Goblin/Guard/Hydra/Slime  Encounter enemies and their combat intents.
card/Card                 Abstract effect with single/multiple-target dispatch.
card/AttackCard            Single-target attack; also used for Crushing Blow.
card/AreaAttackCard        Damage every living enemy; one Empower consumption.
card/BlockCard             Defend, Shield and Fortress share behavior with values.
card/DoubleAttackCard      Apply a fresh next-attack buff.
card/PoisonCard            Apply/refresh Poison on one enemy.
card/WeakAttackCard        Crippling Jab: 3 damage and two-turn Weak.
card/CardRewards          Exactly two offers from the four-card pool; add or skip.
card/Deck                 Owned cards, draw/hand/discard, adding rewards.
status/StatusEffect       Abstract turn/attack hooks and display contract.
status/DoubleAttackEffect One attack consumption; no turn limit within fight.
status/PoisonEffect       Direct damage on start; decrement on each tick.
status/WeakEffect         75% attack damage; duration stacks and ticks at owner turn end.
combat/BattleController   Phase/action validation, multi-target resolution, result.
ui/GameView               Input/output contract for battle and general menus.
ui/ConsoleView            Scanner input, menu/card/status displays, bad input.
ui/SwingView              EDT prompts and asynchronous read-only history dialog.
ui/Menus                  Reusable validated choice and card labels.
exception/InvalidActionException Rejected action, handled without losing a turn.

This demonstrates inheritance, composition, interfaces, polymorphism, generics,
encapsulation, and appropriate exception handling. Classes call abstract parent
contracts rather than selecting effects by card names. Cards hold immutable
configuration; mutable status instances belong to combatants. All exposed list
snapshots are read-only. Maximum HP/MP are now mutable through validated upgrade
methods. The earlier UML in ../design is a reference design, not an updated
snapshot of every implemented class in this version.

TESTS AND VERIFICATION
src/test/java/edu/project/cardgame/BattleTests.java invokes five suites:
BattleTests, RewardStatusTests, AdventureTests, RunHistoryTests, and
DeckOverviewTests. The behavioral tests cover prior combat rules plus
area damage/cost/Empower interaction, exact
reward pool, adding/skipping cards, chest categories/upgrades/rare cards,
two-turn Weak and actual displayed damage, rest healing, two distinct room
offers, optional bosses beyond room three, room-state cleanup, and victory only
from defeating a boss. Hydra thresholds, debuff immunity, escalating bites,
slime Weak, and splits on area damage or poison are also tested.

History tests cover round trips, multiple runs, duplicate IDs, missing files,
malformed/truncated/invalid UTF-8 rows, lock/write/read failures, recovery,
background I/O, terminal statistics and abandoned runs. Tests use temporary
files and do not write personal history. Optional desktop checks:
    java -cp "build/classes;build/test-classes" edu.project.cardgame.SwingSmoke
These exercise the real Swing buttons, history while I/O is blocked, returning
to card/target prompts, persisted rows and history on the final result screen.
Linux CI runs the same desktop checks under Xvfb.

Verified locally with JDK 27 targeting Java 21, with compiler warnings treated
as errors. CI compiles and runs on JDK 21.


WHOLE-DECK OVERVIEW
Click View deck in the Swing header during a card/target choice, reward, route,
rest or end screen. The modal window shows every owned card across all piles;
inspection does not play a card, spend MP, advance a turn or resolve a choice.
Close deck, Escape, or the window close button returns to the pending screen.
Refresh rereads the owned deck. Reopening after accepting a reward includes it.

Each row is an equivalent definition with its physical copy count. Same-name
cards with different MP, effects or implementations remain separate. The type
filter and sort work together: Name, then MP or MP, then name (ascending).
Effect/implementation keys break remaining ties deterministically. All types
removes the filter; Reset also restores name sorting. The Shown line gives
filtered copies and definitions. Whole-deck totals/average/composition never
change with the filter. Average MP weights every physical copy, including
zero-cost cards. Empty decks display zero average and zero percentages.

Categories are exclusive primary types: Attack (ordinary single-target), Area
attack (AOE), Weak attack (direct damage plus Weak), Defence (block), Healing,
and Status (Poison and Empower). Each card counts once, so category counts sum
to the whole deck; displayed percentages may have small rounding differences.

Console: d at any card, target or room-menu prompt opens the same overview.
n sorts name then MP; m sorts MP then name; numbered categories filter;
a shows all types; r resets; b returns to the original prompt; q quits.

Additional classes: card/CardCategory, card/DeckOverview (immutable snapshot,
Entry and Composition records), Card.Definition (grouping value, distinct from
physical Card identity), and ui/DeckDialog (EDT-only inspection).
See ../design/DESIGN.txt for grouping, threading and course-concept rationale.

DeckOverviewTests adds nine behavioral cases: equivalent/different definitions,
combined deterministic sort/filter, copy-weighted statistics, empty results,
immutable/reward-refreshed snapshots, unchanged piles/MP/HP/random sequence,
console pending choices, accepted rewards and EOF/quit. It runs with build.ps1
and Java CI. Optional desktop checks against the packaged executable classes:

  java -cp "build/card-game-adventure.jar;build/test-classes" edu.project.cardgame.SwingSmoke
  java -cp "build/card-game-adventure.jar;build/test-classes" edu.project.cardgame.DeckSwingSmoke

DeckSwingSmoke checks the real Swing controls, sorting/filtering/reset/refresh,
window close, pending card/target/reward/route futures, new rewards, and closing
the owner window. An optional PNG path captures the rendered deck dialog.
