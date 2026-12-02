# JavaDungeon

A Java Swing deck-building dungeon game for the EE3206 group project.

## How to win

**Defeat the boss, the 450 HP Hydra, to win.** Each surviving head attacks once,
and its bites grow stronger every other turn. You can pass up any boss offer.
Choose normal fights to build your deck, visit chests to increase maximum HP or
MP or take a rare card, and use rest rooms to recover. When you have enough HP
to survive its bites and enough damage to knock off heads, choose the boss room.

A normal combat victory lets you take or skip a card. Rest rooms heal up to 10 HP
and return you directly to route selection. Each chest offers one reward of your
choice, either a stat upgrade or a rare card. Defeating the boss ends the run.

**Temporary playtest setting:** Each starting Strike costs 1 MP and deals **50**
base damage. Its normal damage is **6**. Restore `STARTING_STRIKE_DAMAGE` in
`GameController.java` to 6 after testing. The route advice above describes normal balance.

## Build and play

Install JDK 21 or newer. From the repository root in PowerShell:

```powershell
cd card-game
.\build.ps1
java -jar build/card-game-adventure.jar
```

The build compiles for Java 21 and runs the dependency-free behavioral test suites.
It requires no external libraries or downloads.

To reproduce the same random choices:

```powershell
java -jar build/card-game-adventure.jar --seed 42
```

The executable JAR opens the English Swing game. With Java 21+ associated with
JAR files, you can also double-click it. Click a card, then click an enemy to
target it, or click **Cancel** to keep the card and MP. Defence, self effects
and area attacks resolve immediately. Card effects appear below each card's name and MP cost.
Enemy intents appear overhead and include active status modifiers. Click
**End turn** to let enemies act and click a room card to choose your route.

Click **View deck** during combat (including target selection), rewards, or route
selection to inspect every owned card. Equivalent copies share a row with a count.
Use **Type** to filter and **Sort** for name-then-MP or MP-then-name ordering;
**Reset** restores all types and name ordering. Whole-deck totals, average MP,
and category percentages always include every physical copy, while **Shown**
counts only the filtered rows. Closing the dialog preserves the pending choice
and spends no MP or turn. Newly accepted rewards appear when you reopen it.

For the original terminal controls, run `java -jar build/card-game-adventure.jar --console`.
Enter `d` at a card, target, reward, or route prompt to inspect the deck; `b`
returns to that same prompt. The deck menu supports the same sorting/filtering.

## Project files

- [`card-game/README.txt`](card-game/README.txt): complete rules, build instructions, class map, and verification details.
- [`card-game/src/main/java`](card-game/src/main/java): game source.
- [`card-game/src/test/java`](card-game/src/test/java): combat, status, reward, and room-progression tests.
- [`card-game/pom.xml`](card-game/pom.xml): Maven project for IDE import and an optional Maven build.
- [`design/`](design/): original UML and design proposal. These are reference documents and predate some implemented features.
- [`group_project_requirements.md`](group_project_requirements.md): course project requirements.

For NetBeans or IntelliJ, open `card-game` as a Maven project and run
`edu.project.cardgame.app.Main`. The optional Maven build and its test invocation
are described in the detailed README.

## Version control

The `.gitignore` excludes compiled classes, JARs, distribution ZIPs, temporary files,
IDE settings, local configuration, and local lecture-note PDFs. Build the executable
from the source after cloning.
