# JavaDungeon

A Java console deck-building dungeon game for the EE3206 group project.

Fight enemies with attack, block, Empower, and Poison cards. After completing a room,
choose a card reward or skip, then select one of two randomly offered rooms:
normal combat, chest, rest, or boss. Chest rooms provide permanent stat upgrades
or rare cards. Defeat a chosen boss to win; there is no forced final room number.

## Build and play

Install JDK 21 or newer. From the repository root in PowerShell:

```powershell
cd card-game
.\build.ps1
java -jar build/card-game-adventure.jar
```

The build compiles for Java 21 and runs 50 dependency-free behavioral tests.
It requires no external libraries or downloads.

To reproduce the same random choices:

```powershell
java -jar build/card-game-adventure.jar --seed 42
```

Choose cards and menu options by number. In combat, `0` ends the turn; at a target
prompt it cancels targeting. Enter `q` to quit.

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
