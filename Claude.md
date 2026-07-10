# Claude.md — project handoff / working notes

A complete, self-contained **ASCII roguelike** in **Java 21 + Swing**. Ten themed
procedurally-generated floors, 5 races, 15 classes, weapons/armour/jewellery,
spells & tomes, 70+ monsters, a final dragon boss. Content (items/spells/monsters/
races/classes) is **data-driven via JSON** so it can be modded without recompiling. There is also
a **JUnit simulation suite** that Monte-Carlo–runs every race/class combo.

This file is everything you need to pick the project back up.

---

## Environment & build (read this first — there are gotchas)

- **JDK 21 is required** but is NOT the default on this machine.
  - Default `java` on PATH is **1.8**; `JAVA_HOME` points at 17.
  - JDK 21 lives at **`C:\Tools\Java\jdk-21.0.2`**. Always build/run with it:
    ```powershell
    $env:JAVA_HOME = "C:\Tools\Java\jdk-21.0.2"
    mvn clean package
    & "C:\Tools\Java\jdk-21.0.2\bin\java.exe" -jar target\ascii-roguelike.jar
    ```
- **Maven** is installed (chocolatey). It honours `JAVA_HOME`. Maven Central is reachable (deps download fine).
- **PowerShell `-D` gotcha:** `mvn test -Dsim.runs=100` fails ("Unknown lifecycle phase .runs=100"). **Quote it:** `mvn test "-Dsim.runs=100"`. Same for `java "-Dfoo=bar"`.
- **Run scripts:** `run.ps1` / `run.cmd` set `JAVA_HOME` to JDK 21, build if needed, and launch.
- **Console encoding:** the Windows console is not UTF-8; avoid non-ASCII (e.g. em-dash `—`) in printed output — it shows as `�`. Report text is kept ASCII.
- The GUI needs a desktop session; it won't render in a headless/remote-only terminal, but launches fine on the Windows desktop.

### How I verify changes (no human in the loop)
1. `mvn clean package` (compile + shade + run the JUnit sim).
2. Headless model tests (see "Testing" below) run via `java -cp target\ascii-roguelike.jar;<scratch> <TestClass>`.
3. **Headless render check:** paint `GamePanel` onto a `BufferedImage` and write a PNG (a `RenderShot` helper did this) — lets you "see" screens without a window.
4. **GUI smoke:** `Start-Process java -jar ...`, `Start-Sleep 4`, confirm the process is still alive (no startup crash) and stderr is empty, then `Stop-Process`.

---

## Architecture / package layout

```
src/main/java/com/roguelike/
  Main.java                 entry point (Swing on EDT)
  game/     Game (turn engine + all input/mode handling), MessageLog
  ui/       GameFrame, GamePanel (ASCII renderer + every screen/overlay)
  map/      Level, TileType, LevelTheme (10 themes), DungeonGenerator (rooms+corridors, FOV-safe)
  entity/   Entity, Player, Monster, MonsterType (JSON bestiary), Race (JSON, 5), CharClass (JSON, 15), Stats
  item/     Item, Weapon, Armor, Consumable, Trinket, Tome, Inventory, Equipment, ItemRegistry, DamageType
  magic/    Spell, SpellBook (JSON)
  combat/   Combat (hit/damage/status resolution)
  util/     RNG (ThreadLocalRandom), Point, FOV (recursive shadowcasting), GameData (Jackson JSON loader)
src/test/java/com/roguelike/sim/DungeonSimulationTest.java   the JUnit simulation suite
data/       moddable JSON: weapons, armor, trinkets, consumables, spells, monsters (+ data/README.md)
tools/      (none currently; a sprite fetcher existed and was removed)
pom.xml     Java 21 release; deps: jackson-databind 2.18.2, junit-jupiter 5.11.3 (test);
            plugins: compiler, jar, exec, shade (fat runnable jar), surefire 3.2.5
run.ps1 / run.cmd
```

Graphics are **traditional coloured ASCII** in a Swing grid (`GamePanel`: COLS 96 × ROWS 46, cell 11×19). Map viewport is `Game.MAP_WIDTH`=72 × `MAP_HEIGHT`=34. FOV radius 8. (A DCSS sprite version was built earlier and then **reverted to ASCII** at the user's request; sprites are gone.)

---

## Core mechanics (as implemented)

- **Stats:** STR/DEX/INT/CON. `Player.statMod(stat) = floorDiv(stat-10, 2)`. **Modifiers step every 2 points — a ±1 stat change is often a no-op.** (This bit us in balancing: nerfing Ranger DEX 3→2 didn't change Halflings' modifier.)
- **Combat** (`Combat.attack`): `d20 + attacker.attackPower() >= 10 + defender.defensePower()` to hit; natural 20 crits (×2 damage); damage = `attacker.rollDamage()`. Monster traits apply on hit: POISON, CONFUSE (40%), FIRE (extra), REGEN (heals/turn); player POISON weapon envenoms.
- **Action economy (speed)** — every action costs *time* ≈1.0. Player **move/general** actions cost `CharClass.moveSpeed`, **spells** cost `CharClass.spellSpeed`, **attacks** cost the equipped `Weapon.speed`; monsters use `MonsterType.moveSpeed`/`attackSpeed`. All are data fields (JSON), optional, default 1.0; **higher = slower**. `Game.playerClock` accumulates the player's spent time (reset per floor); after each player action `Game.runMonsterEconomy()` advances each *engaged* monster (Chebyshev dist ≤ `AWARENESS`=10), cheapest-clock first, until its `actionClock` catches up to `playerClock` — so a lower-speed actor gets more actions (a 1.5 bow vs a 1.0 monster ≈ the monster acting 1.5× as often). A monster newly waking syncs its clock to `playerClock` (no catch-up burst); a monster's statuses tick per its own action. Speeds surfaced in the sidebar and the look box. The **JUnit sim models this economy too** (`engage` uses the same speed-clock rule), so balance numbers reflect it.
- **Player derived:** attackPower = weaponMod + (level-1) + 2 + trinketAttack; weaponMod uses effDEX for ranged weapons else effSTR; defensePower = equipment.totalDefense + max(0, statMod(effDEX)). Effective stats = base + trinket bonuses. Trinket CON adds **+3 max HP per point** (`Player.refreshEquipmentBonuses()`, call after equipping).
- **Leveling:** kills grant XP (`Player.gainXp`), raising maxHP/maxMP and, every other level, a key stat. `xpToNext = 20 * level`.
- **Spells:** cast via `c`; targeted ones open a cursor. Spell damage/heal adds `max(0, statMod(effINT))` ("spell power"). AoE = radius>0 hits `monstersInArea`. Kinds: DAMAGE/HEAL/DRAIN/POISON/CONFUSE.
- **Ranged attacks:** `f` fires the equipped ranged weapon at a target (reuses targeting cursor). `Weapon.range()` = melee 1, ranged 6 (one-handed) / 8 (two-handed). Requires line of sight (FOV) + in range.
- **Tomes:** items that teach a spell when read from the pack (`i`), if `effIntelligence >= spell.minInt` and not already known. One tome auto-generated per spell.
- **Depth gating (`minDepth`, 1–10):** stronger content only appears deeper.
  - Items: loot pools filtered — `ItemRegistry.weaponIds(depth)`, `armorIds(depth)`, `trinketIds(depth)`, `consumableIds(depth)`, `tomeIds(depth)`.
  - Monsters: each has a depth band `[minDepth, maxDepth]` (both 1–10; `maxDepth` optional, defaults to 10). `DungeonGenerator.populateMonsters` spawns any non-`boss` monster whose band includes the current depth (theme-independent). `maxDepth` was seeded from the original per-theme rosters (deepest theme a monster appeared in, +1) so monsters fade out past their zone. The final dragon is hard-spawned on floor 10; `boss` monsters are excluded from the random pool.
- **UI modes** (`Game.Mode`): NORMAL, INVENTORY, SPELLBOOK, TARGETING, LOOK, HELP, DEAD, VICTORY. Keys: movement arrows/`hjk`/`6`/`yubn` (note **`l` is Look, not east — use `6`/right-arrow**), `.` wait, `g` pickup, `i` pack, `c` spells (was `z`/`c`; **`z` is now autoexplore**), `z` autoexplore, `f` fire, `l` look (cursor + description box, drawn in the sidebar so it never covers the cursor), `?` help, `>` descend, `Tab` cycle target, `Esc` cancel, `R` restart.
- **Autoexplore (`z`, `Game.autoExplore`):** steps toward the nearest unexplored area, one real turn per move (monsters act), halting the instant an enemy or a *newly*-seen item enters view, or when nothing reachable is left. Per step it runs a fresh 8-directional BFS (`stepTowardUnexplored`) over known-walkable, monster-free tiles to the nearest **frontier** (explored tile bordering the unknown, `isFrontier`) and takes the first step of the shortest path. Refuses up-front if an enemy is already visible or the player is confused. Items visible *at the start* of a press are ignored (so re-pressing `z` walks past an item you don't want). Whole thing runs in one keypress (blocks the EDT briefly; ~11 ms to fully explore an empty floor). Verified headless: full floor coverage + termination on monster/item-free levels; over 200 normal levels it stops at enemies/items/fully-explored with no invalid outcomes.
- **Themes:** 10, one per depth (Dungeon→Caves→Crypt→Deep Forest→Sunken Swamp→Ice Caverns→Molten Depths→Ancient Ruins→Abyss→Dragon's Lair). Each defines wall/floor/decor glyphs+colours+descriptions (in `LevelTheme.java`, code — NOT JSON). **Themes are purely cosmetic** — they no longer carry a monster roster; spawning is by `minDepth` alone.
- **Victory:** clear floor 10 incl. the boss (`ancient_dragon`). A subtle fixed bug: `confirmTarget`/`endPlayerTurn` guard against a spell/melee boss-kill being overwritten by DEAD or `Mode.NORMAL`.

---

## Data-driven content & modding

Items, spells, monsters, **races and classes** are defined in `data/*.json` (arrays of flat objects), loaded at runtime by **`com.roguelike.util.GameData`** using **Jackson**. Field reference is in **`data/README.md`**.

- **`Race` and `CharClass` are NOT enums** — they were converted to registry-backed `final class`es (same pattern as `MonsterType`): a static block loads `data/races.json`/`data/classes.json` into an insertion-ordered map, exposing `all()` (List, selection-screen order), `get(id)` and `count()`. Public `final` fields match the old enum fields so field-access call sites were unchanged. Two behaviours that used to be hardcoded `switch (charClass)` / `== CharClass.RANGER` are now data: **`levelUpStat`** (STR/DEX/INT/CON, the every-other-level attribute bump — `Player.levelUp`) and **`prefersRanged`** (a non-caster that still kites with a bow — read by the sim). Adding a race/class is pure JSON, discovered at launch (verified: a "Gnome Gunslinger" was built from an external override with zero recompile).
- **Loading order:** `GameData` first looks for an external `data/<kind>.json` next to the game (override dir with `-Droguelike.data=<path>`); if absent it falls back to the copy **bundled in the jar** (Maven copies `data/` into the jar via a `<resource>`; the shade plugin keeps it). So overrides are per-file and a missing/edited file degrades gracefully. **Note: an override is a full replacement of that kind**, not a merge — to add one race you copy all 5 plus the new one into an external `races.json`.
- **Colours** are `"#RRGGBB"` hex. **Glyphs** are derived in code (weapon reach/2H, armour slot, scroll vs potion, monster's own glyph field), except monsters store their glyph char.
- **Adding content requires no recompile** — edit the JSON, relaunch (the shaded jar reads external `data/`). Proven: "Claude's Big Stick" (weapon) and "Claude" (monster) were added by JSON only.
- **Monster spawning is by depth band `[minDepth, maxDepth]`.** Any non-`boss` monster in `monsters.json` whose band includes the floor's depth can spawn there — so a *new* JSON monster appears automatically on floors within its band, no theme wiring needed (`maxDepth` is optional and defaults to 10). (The old per-theme monster roster and the JSON `themes` opt-in field were removed; themes are now cosmetic only.)
- **Enums must match names exactly:** `damageType` (PHYSICAL/FIRE/ICE/LIGHTNING/POISON/HOLY/DARK), Armor `slot` (BODY/SHIELD/HELMET/GLOVES/BOOTS/CLOAK), Trinket `slot` (RING/AMULET), Consumable `effect`, Spell `kind`, Monster `trait`, CharClass `levelUpStat` (STR/DEX/INT/CON).
- **Regenerating JSON from code:** the JSON was originally produced by throwaway "dumper" mains that iterated the (then code-based) registries and wrote hex colours + fields. If you refactor, that pattern (`ItemRegistry.weaponIds()`+`get()`, `SpellBook.all()`, `MonsterType.all()`) is the way to re-emit.

### Current content counts
- **155 items** = 57 weapons (incl. `claudes_big_stick`, floor 8+) + 34 armour (6 slots) + 12 trinkets + 19 potions/scrolls + 33 tomes (one per spell).
- **33 spells** (D&D-inspired: Ray of Frost … Meteor Swarm) with `minDepth` and `minInt`.
- **71 monsters** = 70 base + `claude` (floor 5+ REGEN bruiser; spawns on any floor >= its `minDepth` of 5, like every other monster).

---

## Simulation test suite

`src/test/java/com/roguelike/sim/DungeonSimulationTest.java` — JUnit 5. Runs **every race × class combo × 1,000 runs = 75,000** headless sims **in parallel** (~5–7 s).

- Run: `mvn test` (default 1,000) or `mvn test "-Dsim.runs=100"`.
- Output goes to `target/surefire-reports/TEST-com.roguelike.sim.DungeonSimulationTest.xml` under `<system-out>` (and console). Extract with a quick Python `re`/`html.unescape` on that CDATA.
- **Reports:** per combo — average floor of death, wins, most popular weapon among winning runs; and per floor — the monster with the most kills as a % of that floor's kills.
- **Why parallel is safe:** `RNG` was refactored to `ThreadLocalRandom` (thread-safe, contention-free). All registries are immutable static; sims use per-run `Player`/`Level` instances.
- **Sim combat model** (deliberately simple, but faithful): the character fully clears each floor, equips best-by-damage gear (Rangers & casters **prefer a ranged weapon**), learns qualifying tomes, quaffs potions when low, **gains XP/levels** (this was a critical fix — without it everyone stayed at level-1 HP and nobody won), rests 25% between floors. **Combat is the REAL `Combat.attack`** — no duplicated copy; the sim passes a `null` `MessageLog` (`NO_LOG`), which `Combat.attack` accepts and skips message-string building for, so headless runs stay fast (~5-6s for 75k). **Engagements run on the real action economy** (`engage`): a **kiting phase** (free ranged/spell shots while a *melee* monster closes a 4-8 tile gap; each side acts on a speed clock, so a slow 1.5 bow gets fewer shots than a fast dagger/thrown; 12% "imperfect kite" chance; none vs ranged monsters) then a **melee duel** where player and monster trade blows by the same clock rule (whoever isn't ahead acts; cost = weapon/spell speed vs monster attack speed). **AoE spells splash** onto `radius*2` extra foes at full damage (this models casters' crowd-clear — see balance notes).
- Note: melee/ranged **attacks are now single-sourced** through `Combat.attack` (game and sim share it). What remains sim-only is **spell resolution** — the sim's `castDamageSpell` (incl. the AoE `radius*2` splash) mirrors `Game.resolveSpell` rather than reusing it (spell casting is tangled with targeting/UI in `Game`). Keep those two spell paths conceptually in sync; combat no longer needs syncing.

---

## Balance state (current)

Iteratively tuned via the sim. **Race/class stats now live in `data/races.json` / `data/classes.json`** (no recompile needed to retune — just edit the JSON and re-run `mvn test`). Latest tweaks (they change the **real game** too):
- **Ranger** made a **pure non-magic archer**: removed `frostbite`, `mpBase`/`mpPerLevel` 3/2 → **0/0**, INT 1 → 0, added `prefersRanged: true`. NOTE: this did **not** lower its win rate (the sim was wasting kiting rounds casting near-zero-power frostbite instead of firing the stronger bow, so removing it slightly *helped*). Ranger dominance is the DEX-scaled bow + long kite window, not the spell — see open threads.
- **Halfling** DEX 4 → **3** (was over-amplifying every DEX build).
- **Ranger** DEX 3 → **2** (tiny nerf; only bit odd-total races due to stat stepping).
- **Monk** hpPerLevel 5 → **4** (tiny).
- **Glass-cannon buffs** (higher mana/level, +1 HP/level for the two squishiest, identity preserved):
  - Mage mpBase/perLvl 8/5 → **10/8**
  - Sorcerer 6hp/3, 9/5 → **hp 6/4, mp 12/9**
  - Necromancer 6hp/3, 8/5 → **hp 6/4, mp 11/9**
  - Warlock mp 7/4 → **9/7**
- **AoE modeling** added to the sim (radius*2 full-damage splash) — the real reason casters were losing (the sim had ignored their AoE).

**IMPORTANT — numbers below are POST-action-economy + real-`Combat` sim** (the two together reshaped balance; earlier percentages are obsolete). Because every action now costs time, **slow weapons/bows are penalised** and win rates dropped across the board. Rough outcome (wins per 1,000, `sim.runs=1000`): field is much flatter — **mean ≈47/1000, max ≈252** (Halfling Ranger), only one combo above 250. The old Ranger dominance is gone: the 1.5-speed bow lets monsters act ~1.5× per shot, so **Ranger fell to Halfling 25% / Elf 10% / Human 8% / Orc–Dwarf ≈0%**. Fast **thrown weapons** (Tomahawk 1.2, Javelin) now win most runs; **Assassins** rose (Elf 20%, Halfling 16%). This is a fresh balance baseline — re-tune from here (speeds in JSON are the new primary lever, alongside stats/HP/MP).

**Known outliers still >25%** (left intentionally — user asked only for *tiny* nerfs to these): Halfling/Elf/Human **Ranger**, Elf **Assassin** (~26%). The effective lever to rein Rangers in further is DEX (but stepping makes single-point nerfs unreliable) or the kiting parameters in the sim.

---

## Testing approach & scratch tests

The **only committed test** is the JUnit sim. During development I used many **throwaway single-file tests** run from the session scratchpad (not in the repo), e.g.: `SmokeTest` (fuzz all combos, no crash), `DepthTest`/`MonsterDepthTest` (gating invariants over hundreds of generated levels), `SpellTest`, `ItemCountTest`, `RangedTest`, `FixTest`, `ModTest` (external-JSON override add/remove), `ClaudeStickTest`/`ClaudeMonsterTest` (mod verification), `RenderShot` (paint screens to PNG). Pattern: `javac -cp target\ascii-roguelike.jar -d <scratch> Foo.java` then `java "-Djava.awt.headless=true" -cp "target\ascii-roguelike.jar;<scratch>" Foo`. Recreate as needed — they're cheap and effective. **Watch for BOM:** don't create `.java` via PowerShell `Set-Content -Encoding utf8` (adds a BOM that breaks `javac`); use the Write tool.

---

## Gotchas cheat-sheet
- Build with JDK 21 (`JAVA_HOME`); default java is 1.8.
- Quote `-D...` args in PowerShell.
- Stat modifiers step every 2 → ±1 stat is often a no-op; prefer HP/MP/-perLevel knobs for reliable tuning.
- Keep printed output ASCII (console encoding).
- `l` = Look (not vi-east); east is `6`/right arrow.
- Monsters spawn by depth band `[minDepth, maxDepth]` (theme-independent); `boss` monsters are excluded from the random pool. `kobold_shaman` was an orphan (in no original roster) and is now spawnable on floors 1–2.
- Editing `data/*.json` mods the game with no recompile (external dir overrides bundled).
- The shaded jar (`target/ascii-roguelike.jar`) bundles Jackson + data and is the runnable artifact.

## Possible next steps / open threads
- Smarter caster AI in the sim (open with AoE on packs, retreat-to-heal, prioritise high-tier tomes) to see the ceiling for Sorcerer/Necromancer.
- Optionally move `LevelTheme` (cosmetic tiles/colours/descriptions) to JSON too, for full theme modding.
- Further rein in Ranger/Assassin if a tighter <25% spread is wanted.
- Save/load, gold shops, status bar polish, sound — none implemented.
