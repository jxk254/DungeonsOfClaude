# Dungeons of Claude

A complete, self-contained ASCII roguelike written in **Java 21** with a Swing-rendered
ASCII interface. Descend ten themed dungeon levels, choosing from **5 races** and
**15 classes**, wielding an arsenal of weapons and spells against **70 monster
types** — culminating in a fight against the Ancient Red Dragon.

Runtime is just the JDK and Swing; the only library dependency is **Jackson**
(used to read the JSON data files), which is shaded into the runnable jar.

---

## Requirements

- **JDK 21** (the project is configured for `--release 21`).
- **Maven 3.9+** to build.

This machine has JDK 21 at `C:\Tools\Java\jdk-21.0.2`. The default `java` on the
`PATH` is older, so build/run commands set `JAVA_HOME` explicitly (the helper
scripts below do this for you).

## Build & run

The quickest way (builds if needed, then launches):

```powershell
.\run.ps1          # PowerShell
run.cmd            # cmd.exe
```

Or manually with Maven:

```powershell
$env:JAVA_HOME = "C:\Tools\Java\jdk-21.0.2"
mvn clean package
& "$env:JAVA_HOME\bin\java.exe" -jar target\ascii-roguelike.jar
```

You can also run without packaging: `mvn exec:java`.

---

## Simulation test suite

A JUnit 5 suite ([DungeonSimulationTest](src/test/java/com/roguelike/sim/DungeonSimulationTest.java))
runs a headless Monte-Carlo simulation of the dungeon for **every race × class
combo, 1,000 times each** (75,000 runs). Each simulated hero fully clears every
floor, equips the best weapon/armour/jewellery it finds, learns spell tomes it
qualifies for, quaffs potions when low, gains XP/levels, and descends until it
dies or beats the floor-10 boss. It renders nothing and runs the combos in
parallel, finishing in a few seconds.

```powershell
$env:JAVA_HOME = "C:\Tools\Java\jdk-21.0.2"
mvn test                     # 1,000 runs per combo (default)
mvn test "-Dsim.runs=100"    # fewer runs for a quick pass
```

It prints, per race/class combo: **average floor of death**, **number of dungeon
wins**, and the **most popular weapon among winning runs**; plus, for **each
floor**, the monster with the most kills as a percentage of that floor's kills.

The simulation resolves combat with the **same code the real game uses**
(`Combat.attack`) and on the **same action economy** — every action costs time by
its speed, so slow heavy weapons and bows trade fewer blows than fast daggers and
thrown weapons. There's a **kiting** phase (ranged/spell classes fire while a melee
monster closes the gap, with the number of free shots governed by the speed clock)
followed by a melee trade. Because the sim now mirrors the real turn economy, its
win rates track the played game — currently a fairly flat field where fast
thrown-weapon skirmishers (Assassins especially) and Halflings do best, slow
weapons underperform, and no single build runs away with it.

---

## How to play

1. **Title screen** — press **Enter**.
2. **Choose a race** — Up/Down (or `a`–`e`), then **Enter**.
3. **Choose a class** — Up/Down (or `a`–`o`), then **Enter**. Classes marked `*`
   can cast spells.
4. Explore, fight, loot, and find the down-stairs (`>`) on each level.

Turns run on an **action economy**: every action takes *time* according to a
speed (≈1.0). Your movement uses your class speed, spells your class's spell
speed, and attacks your **weapon's** speed; monsters have their own move and
attack speeds. A faster (lower-speed) actor gets more turns — so a slow heavy
weapon or bow may let a quick monster strike twice between your blows. Your
speeds show in the sidebar; a monster's show when you **look** (`l`) at it.

### Controls

| Keys | Action |
|------|--------|
| Arrow keys / `h j k` / `6` | Move (orthogonal — `6` moves east) |
| `y u b n` | Move (diagonal) |
| `.` | Wait a turn |
| `g` | Pick up an item under you (asks which if several are piled there) |
| `d` | Drop an item from your pack onto the floor |
| `i` | Open inventory (then a letter to use/equip) |
| `c` | Open spellbook (then a letter to cast) |
| `z` | **Auto-explore** — travel toward unexplored areas, stopping at any enemy or item |
| `f` | **Fire** your equipped ranged weapon at a target |
| `l` | **Look** — move a cursor to inspect any tile |
| `?` | Show the full list of key commands |
| `>` | Descend stairs (when standing on `>`) |
| `f` / `Enter` | Confirm a spell / scroll / ranged target |
| `Tab` | Cycle targets while aiming |
| `Esc` | Cancel current menu/targeting/look |
| `R` | Restart (on the death/victory screen) |

Move into a monster to attack it in melee. Ranged attacks (`f`), spells (`c`) and
offensive scrolls open a targeting cursor — the nearest visible enemy is
auto-selected; nudge the `*` with the movement keys, `Tab` to cycle targets, and
press `f`/`Enter` to loose. A bow/crossbow reaches 8 tiles; thrown weapons and
slings reach 6. You must have line of sight to the target.

> **Note:** `l` is the Look command (not vi-style "move east"). Use the right
> arrow or `6` to move east. Press `?` at any time in-game for the full list.

### Look mode (`l`)

Press `l` to drop a highlighted cursor onto your tile, then move it with the
movement keys. A small box follows the cursor and describes whatever occupies
that space:

- **Creatures** in view — name, a note on their behaviour (ranged, poison,
  confusion, regeneration, fire), and current HP / attack / defence.
- **Items** lying on the ground — what they are and their stats.
- **The architecture of the level** — the wall type, floor, obstructions
  (pillars, trees, lava, ice spires, …) and stairs, described in the flavour of
  the current dungeon theme. Explored-but-unseen tiles are shown from memory.

Press `Esc` (or `l` again) to stop looking. Looking never consumes a turn.

---

## Game content

- **5 races**: Human, Elf, Dwarf, Orc, Halfling — each with distinct attribute
  modifiers.
- **15 classes**: Warrior, Knight, Barbarian, Paladin, Ranger, Rogue, Assassin,
  Monk, Bard, Mage, Sorcerer, Warlock, Necromancer, Druid, Cleric — with unique
  stat growth, starting gear and spells.
- **10 hand-themed levels**, changing the scenery/tiles as you descend:
  the Dungeon → Caves → Crypt → Deep Forest → Sunken Swamp → Ice Caverns →
  Molten Depths → Ancient Ruins → the Abyss → the Dragon's Lair. (Themes are
  cosmetic; which monsters appear is set by each monster's minimum floor.)
- **70 monster types** with per-monster stats and special traits (poison, ranged,
  confusion, regeneration, fire). Each has a **depth band** (minimum and maximum
  floor), and that alone decides where it spawns, so dangerous monsters never
  appear too early and weak ones fade out as you descend; difficulty scales with depth.
- **190 distinct items** (roster inspired by DCSS, NetHack, Angband and a dash of
  Dungeon Crawler Carl):
  - **70 weapons** — daggers, swords, axes, polearms, maces, thrown & ranged
    weapons, caster implements, rare elemental/demonic/holy blades, and improvised
    oddities (crowbar, cattle prod, chainsaw, flare gun…).
  - **48 armour pieces** across six slots — body armour (rags to dragon scales,
    plus a hazmat suit and kevlar vest), shields, helmets, gloves, boots and cloaks.
  - **18 rings & amulets** granting attribute and combat bonuses.
  - **19 potions & scrolls** — healing, mana, stat/vitality boosts,
    experience, teleport, mapping, lightning, fireball, fear and torment.
  - **35 spell tomes** — one for every spell, studied (`i`, then the letter) to
    learn it permanently.
- **35 spells** (Dungeons & Dragons-inspired) across damage, healing, life-drain,
  poison, confusion, a melee empowerment (Divine Aura) and a protective ward
  (Shield), including area-of-effect blasts — from Ray of Frost and Cure Wounds up
  to Cone of Cold, Disintegrate and Meteor Swarm. You start with your class's
  spells and learn more from tomes.
- **Depth-gated loot** — every item has a minimum floor, so the stronger gear
  (plate, dragon armours, elemental/demonic weapons, jewellery, potent
  potions/scrolls, high-level spell tomes) only starts appearing on deeper
  levels; the first floors drop only basic equipment.
- **Spell tomes gate on wits, not just depth** — a mightier spell's tome is
  found deeper *and* requires a minimum **Intelligence** to study, so raw casters
  must grow their INT (levels, potions, rings) before they can learn the
  strongest magic.
- Field-of-view lighting, procedurally generated rooms & corridors, character
  levelling, gold, and a final boss with a victory screen.

---

## Project layout

```
src/main/java/com/roguelike/
  Main.java                 entry point
  game/     Game (turn engine, input), MessageLog
  ui/       GameFrame, GamePanel (rendering + all screens)
  map/      Level, TileType, LevelTheme (10 themes), DungeonGenerator
  entity/   Entity, Player, Monster, MonsterType (JSON-loaded bestiary),
            Race (5), CharClass (15), Stats
  item/     Item, Weapon, Armor, Consumable, Inventory, Equipment,
            ItemRegistry, DamageType
  magic/    Spell, SpellBook (13 spells)
  combat/   Combat (hit/damage/status resolution)
  util/     RNG, Point, FOV (shadowcasting), GameData (Jackson JSON loader)
data/       moddable JSON definitions — weapons, armor, trinkets,
            consumables, spells, monsters (see data/README.md)
```

## Modding — data files

Items, spells and monsters are **defined in JSON**, not code, so you can change
the game without recompiling. Edit the files in [data/](data/) — `weapons.json`,
`armor.json`, `trinkets.json`, `consumables.json`, `spells.json`,
`monsters.json` — to add, remove or rebalance content; changes apply on the next
launch. The game reads
this `data/` folder if present and otherwise falls back to the copies bundled in
the jar, so overrides are per-file and safe. Full field reference:
[data/README.md](data/README.md). (JSON is parsed with Jackson, shaded into the
jar so the game still runs from a single file.)

Rendering is traditional ASCII: each creature, item and tile is a coloured glyph
on a grid (`@` is you, letters are monsters, `#` walls, `.` floor, `>`/`<`
stairs, `!` potions, `?` scrolls, `)`/`/`/`}` weapons, `[` armour).
