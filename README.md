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

## Run history

Click **History** (Alt+H) during play or on the victory/defeat screen. **Back to
game**, Escape, or closing the history window returns to the same prompt. The
read-only table lists completed runs newest first, with local completion time,
victory/defeat, rooms cleared, remaining HP, and total owned cards.

Victory and defeat are recorded once. Cleared rooms include completed normal
fights, chests, rests, and the defeated boss; the room where you die does not
count. Quitting, closing the game, EOF, or abandoning a run creates no entry.
This is history only; it does not save or resume a game.

Terminal history is shown after a run. To read it without starting a game:

```powershell
java -jar build/card-game-adventure.jar --history
```

History lives in `<user.home>/.javadungeon/run-history.tsv` (normally
`C:\Users\<you>\.javadungeon\run-history.tsv` on Windows), independent of the
launch folder. No setup is needed. Console timestamps use UTC. A missing file
means an empty history. Malformed rows are skipped with a notice, and existing
bytes are preserved. If saving fails, the result screen/history warns you and
keeps that run visible for this session only. Correct the file/folder permissions
before the next run; failed saves are not automatically retried.

An immutable run summary and a small storage interface keep game logic separate
from file handling. A single background worker performs UTF-8 reads and locked,
append-only writes; Swing only receives immutable snapshots on the EDT. See the
[implemented history design](design/RUN_HISTORY.txt) for the format and lifecycle.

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

Every PR to `main` runs Java 21 checks on Linux and Windows. Windows uses the
documented `card-game/build.ps1` build; both platforms run the behavioral
regression suites and launch the packaged JAR in isolated temporary folders.
Linux also runs Swing navigation tests against the packaged classes under Xvfb.
The existing **Java build and tests** check succeeds only when both platform
jobs pass. Require that check in the branch protection/ruleset for `main`.

The gate also requires Maven packaging and reviewer safety tests. Rare-card
regression coverage compares complete offer sequences for identical seeds and
actions. Packaged-audio checks run against Linux, Windows, and Maven JARs: when
audio source or packaged audio is present, `title.wav`, `battle.wav`, and `boss.wav`
must all be included and readable without a sound device. Revisions with no audio
feature report an explicit skip. These tests detect feature defects; they do not
change reward generation or fix resource packaging automatically.

For every bug fix, add a test for the triggering scenario to the relevant suite
and register it in its runner. Verify that it fails with the buggy behavior and
passes with the fix. The PR template records that evidence; CI executes the
tests, but cannot determine whether each fix has adequate regression coverage.

After building, run the packaged JAR checks locally from `card-game`:

```powershell
java -ea -cp build/test-classes edu.project.cardgame.PackagedJarSmoke build/card-game-adventure.jar
```

These checks cover history-only startup, console startup with quit or EOF,
invalid/missing seeds, and unknown options. They check exit codes and output,
enforce process timeouts, and use a temporary user home to protect personal history.

The `.gitignore` excludes compiled classes, JARs, distribution ZIPs, temporary files,
IDE settings, local configuration, and local lecture-note PDFs. Build the executable
from the source after cloning.

## AI pull request review

The DeepSeek reviewer adds an **AI review** check with pass, changes-needed, or
human-review outcomes. It reads PR code without executing it and reports concrete
findings and suggested regression tests. Sensitive changes require an explicit
maintainer review; API failures or incomplete output never count as approval.
Its offline safety tests are included in **Java build and tests**.

Automatic AI review starts after Java CI completes, using trusted code from `main`.
It does not require enabling GitHub's restricted `pull_request_target` event.

Setup requires the `DEEPSEEK_API_KEY` repository Actions secret and the workflow
merged into `main`. Keep human approvals during the initial trial; requiring the
AI check and changing approval rules is a separate repository-setting step.
See [AI review setup and policy](.github/ai-review/README.md) for activation,
human overrides, data sent to DeepSeek, and limitations.
