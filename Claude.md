# Claude.md — project handoff / working notes

A complete, self-contained **ASCII roguelike** in **Java 21 + Swing**. Ten themed
procedurally-generated floors, 5 races, 15 classes, weapons/armour/jewellery,
spells & tomes, 70+ monsters, a final dragon boss. Content (items/spells/monsters)
is **data-driven via JSON** so it can be modded without recompiling. There is also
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
  entity/   Entity, Player, Monster, MonsterType (JSON bestiary), Race (5), CharClass (15), Stats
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
- **Player derived:** attackPower = weaponMod + (level-1) + 2 + trinketAttack; weaponMod uses effDEX for ranged weapons else effSTR; defensePower = equipment.totalDefense + max(0, statMod(effDEX)). Effective stats = base + trinket bonuses. Trinket CON adds **+3 max HP per point** (`Player.refreshEquipmentBonuses()`, call after equipping).
- **Leveling:** kills grant XP (`Player.gainXp`), raising maxHP/maxMP and, every other level, a key stat. `xpToNext = 20 * level`.
- **Spells:** cast via `z`; targeted ones open a cursor. Spell damage/heal adds `max(0, statMod(effINT))` ("spell power"). AoE = radius>0 hits `monstersInArea`. Kinds: DAMAGE/HEAL/DRAIN/POISON/CONFUSE.
- **Ranged attacks:** `f` fires the equipped ranged weapon at a target (reuses targeting cursor). `Weapon.range()` = melee 1, ranged 6 (one-handed) / 8 (two-handed). Requires line of sight (FOV) + in range.
- **Tomes:** items that teach a spell when read from the pack (`i`), if `effIntelligence >= spell.minInt` and not already known. One tome auto-generated per spell.
- **Depth gating (`minDepth`, 1–10):** stronger content only appears deeper.
  - Items: loot pools filtered — `ItemRegistry.weaponIds(depth)`, `armorIds(depth)`, `trinketIds(depth)`, `consumableIds(depth)`, `tomeIds(depth)`.
  - Monsters: each has `minDepth`; `DungeonGenerator.populateMonsters` filters the theme roster by it (with an empty-roster guard).
- **UI modes** (`Game.Mode`): NORMAL, INVENTORY, SPELLBOOK, TARGETING, LOOK, HELP, DEAD, VICTORY. Keys: movement arrows/`hjk`/`6`/`yubn` (note **`l` is Look, not east — use `6`/right-arrow**), `.` wait, `g` pickup, `i` pack, `z`/`c` spells, `f` fire, `l` look (cursor + description box, drawn in the sidebar so it never covers the cursor), `?` help, `>` descend, `Tab` cycle target, `Esc` cancel, `R` restart.
- **Themes:** 10, one per depth (Dungeon→Caves→Crypt→Deep Forest→Sunken Swamp→Ice Caverns→Molten Depths→Ancient Ruins→Abyss→Dragon's Lair). Each defines wall/floor/decor glyphs+colours+descriptions and a monster roster (in `LevelTheme.java`, code — NOT JSON).
- **Victory:** clear floor 10 incl. the boss (`ancient_dragon`). A subtle fixed bug: `confirmTarget`/`endPlayerTurn` guard against a spell/melee boss-kill being overwritten by DEAD or `Mode.NORMAL`.

---

## Data-driven content & modding

Items and spells and monsters are defined in `data/*.json` (arrays of flat objects), loaded at runtime by **`com.roguelike.util.GameData`** using **Jackson**. Field reference is in **`data/README.md`**.

- **Loading order:** `GameData` first looks for an external `data/<kind>.json` next to the game (override dir with `-Droguelike.data=<path>`); if absent it falls back to the copy **bundled in the jar** (Maven copies `data/` into the jar via a `<resource>`; the shade plugin keeps it). So overrides are per-file and a missing/edited file degrades gracefully.
- **Colours** are `"#RRGGBB"` hex. **Glyphs** are derived in code (weapon reach/2H, armour slot, scroll vs potion, monster's own glyph field), except monsters store their glyph char.
- **Adding content requires no recompile** — edit the JSON, relaunch (the shaded jar reads external `data/`). Proven: "Claude's Big Stick" (weapon) and "Claude" (monster) were added by JSON only.
- **Monsters need a theme to spawn.** Theme→monster rosters live in `LevelTheme.java` (code). A *new* JSON monster won't appear unless it lists theme names in an optional **`themes`** array (the mod extension point). Existing monsters have no `themes` and use the code roster.
- **Enums must match names exactly:** `damageType` (PHYSICAL/FIRE/ICE/LIGHTNING/POISON/HOLY/DARK), Armor `slot` (BODY/SHIELD/HELMET/GLOVES/BOOTS/CLOAK), Trinket `slot` (RING/AMULET), Consumable `effect`, Spell `kind`, Monster `trait`.
- **Regenerating JSON from code:** the JSON was originally produced by throwaway "dumper" mains that iterated the (then code-based) registries and wrote hex colours + fields. If you refactor, that pattern (`ItemRegistry.weaponIds()`+`get()`, `SpellBook.all()`, `MonsterType.all()`) is the way to re-emit.

### Current content counts
- **155 items** = 56 weapons (incl. `claudes_big_stick`, floor 8+) + 34 armour (6 slots) + 12 trinkets + 19 potions/scrolls + 33 tomes (one per spell).
- **33 spells** (D&D-inspired: Ray of Frost … Meteor Swarm) with `minDepth` and `minInt`.
- **71 monsters** = 70 base + `claude` (floor 5+ REGEN bruiser, opts into floor-5-and-deeper themes via `themes`).

---

## Simulation test suite

`src/test/java/com/roguelike/sim/DungeonSimulationTest.java` — JUnit 5. Runs **every race × class combo × 1,000 runs = 75,000** headless sims **in parallel** (~5–7 s).

- Run: `mvn test` (default 1,000) or `mvn test "-Dsim.runs=100"`.
- Output goes to `target/surefire-reports/TEST-com.roguelike.sim.DungeonSimulationTest.xml` under `<system-out>` (and console). Extract with a quick Python `re`/`html.unescape` on that CDATA.
- **Reports:** per combo — average floor of death, wins, most popular weapon among winning runs; and per floor — the monster with the most kills as a % of that floor's kills.
- **Why parallel is safe:** `RNG` was refactored to `ThreadLocalRandom` (thread-safe, contention-free). All registries are immutable static; sims use per-run `Player`/`Level` instances.
- **Sim combat model** (deliberately simple, but faithful): the character fully clears each floor, equips best-by-damage gear (Rangers & casters **prefer a ranged weapon**), learns qualifying tomes, quaffs potions when low, **gains XP/levels** (this was a critical fix — without it everyone stayed at level-1 HP and nobody won), rests 25% between floors. Each monster: a **kiting phase** (free ranged/spell rounds while a *melee* monster closes; bounded by mana/ammo + an 18% "imperfect kite" hit chance; none vs ranged monsters) then a **melee duel**. **AoE spells splash** onto `radius*2` extra foes at full damage (this models casters' crowd-clear — see balance notes). Combat is re-implemented inline (`resolveAttack`) mirroring `Combat` but without message-string building, for speed.
- Note: the sim's AoE splash is **sim-only** (the real game already resolves AoE in `Game.resolveSpell`). Two implementations of spell-power/AoE exist (game vs sim) — keep them conceptually in sync.

---

## Balance state (current)

Iteratively tuned via the sim. Latest tweaks (all in `Race.java`/`CharClass.java`, i.e. they change the **real game** too):
- **Halfling** DEX 4 → **3** (was over-amplifying every DEX build).
- **Ranger** DEX 3 → **2** (tiny nerf; only bit odd-total races due to stat stepping).
- **Monk** hpPerLevel 5 → **4** (tiny).
- **Glass-cannon buffs** (higher mana/level, +1 HP/level for the two squishiest, identity preserved):
  - Mage mpBase/perLvl 8/5 → **10/8**
  - Sorcerer 6hp/3, 9/5 → **hp 6/4, mp 12/9**
  - Necromancer 6hp/3, 8/5 → **hp 6/4, mp 11/9**
  - Warlock mp 7/4 → **9/7**
- **AoE modeling** added to the sim (radius*2 full-damage splash) — the real reason casters were losing (the sim had ignored their AoE).

Rough outcome (wins per 1,000): Rangers still top (Halfling 56%, Elf 49%, Human 41%); nimble skirmishers (Assassin/Monk/Bard/Rogue) ~15–26%; tanky melee (Knight/Barbarian) grind to floors 6–7 with ~2–5% wins; **glass cannons now ~10–25% on caster races (Elf/Halfling/Human)** and ~0–1% on brute races (Orc/Dwarf) — which is the intended identity.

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
- Monsters need a theme (code roster) or a JSON `themes` list to spawn.
- Editing `data/*.json` mods the game with no recompile (external dir overrides bundled).
- The shaded jar (`target/ascii-roguelike.jar`) bundles Jackson + data and is the runnable artifact.

## Possible next steps / open threads
- Smarter caster AI in the sim (open with AoE on packs, retreat-to-heal, prioritise high-tier tomes) to see the ceiling for Sorcerer/Necromancer.
- Optionally move `LevelTheme` (tiles + rosters) to JSON too, for full theme modding.
- Further rein in Ranger/Assassin if a tighter <25% spread is wanted.
- Save/load, gold shops, status bar polish, sound — none implemented.
