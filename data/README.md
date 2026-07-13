# Game data files (moddable)

These JSON files define the game's **items, spells, monsters, playable races and
playable classes**. Edit them to add, remove or tweak content — no code changes
or recompiling needed. Changes take effect the next time you launch the game.

## How loading works

For each kind the game first looks for the file in this `data/` folder (next to
where you run the game). If it isn't found there, it uses the copy bundled
inside the jar. So you can override just the files you want to change, and a
malformed or deleted file simply falls back per-kind. Point the game at a
different folder with `-Droguelike.data=/path/to/folder` if you prefer.

Each file is a JSON **array of objects**. `id` must be unique within its file.
Colours are `"#RRGGBB"` hex. Map glyphs are chosen automatically (by weapon
reach/handedness, armour slot, scroll vs potion, etc.), so you don't set them.

## `weapons.json`
`id`, `name`, `color`, `dice`, `sides`, `bonus` (damage = roll `dice`×`sides` + `bonus`),
`damageType` (`PHYSICAL FIRE ICE LIGHTNING POISON HOLY DARK`), `ranged` (bool),
`twoHanded` (bool), `value`, `minDepth` (1-10, shallowest floor it can drop on),
`speed` (action-economy time an attack costs; optional, default 1.0 — light blades
~0.8, one-handers 1.0, two-handers ~1.3-1.4, bows/crossbows ~1.5-1.6; higher = slower).

## `armor.json`
`id`, `name`, `color`, `defense`, `slot` (`BODY SHIELD HELMET GLOVES BOOTS CLOAK`),
`value`, `minDepth`.

## `trinkets.json`
`id`, `name`, `color`, `slot` (`RING AMULET`), `str`, `dex`, `int`, `con`,
`atk`, `def` (passive bonuses), `value`, `minDepth`.

## `consumables.json`
`id`, `name`, `color`, `effect`, `magnitude`, `value`, `minDepth`.
`effect` is one of: `HEAL RESTORE_MANA FULL_HEAL CURE_POISON TELEPORT STRENGTH
DEXTERITY INTELLECT MAX_HP MAX_MP EXPERIENCE MAGIC_MAP LIGHTNING_SCROLL
FIREBALL_SCROLL FEAR TORMENT`. (Names containing "Scroll" render as `?`, others `!`.)

## `monsters.json`
`id`, `name`, `glyph` (single character drawn on the map), `color`, `hp`,
`attack`, `defense`, `dice`, `sides`, `bonus` (its attack damage = roll
`dice`×`sides` + `bonus`), `damageType`, `xp` (awarded when slain), `trait`
(`NONE RANGED POISON CONFUSE REGEN FIRE`), `boss` (bool), `minDepth` (1-10,
shallowest floor it may spawn on), `maxDepth` (1-10, deepest floor it may spawn
on — optional, defaults to 10), `moveSpeed` and `attackSpeed` (action-economy time
a move / an attack costs; optional, default 1.0; higher = slower). Which monsters appear on a floor is decided
**solely by the depth band**: any non-`boss` monster whose `[minDepth, maxDepth]`
range includes the current depth may spawn. The level theme is purely cosmetic
and does not affect spawning. `boss` monsters are never placed by the random
spawner (the final dragon is placed by the game).

## `spells.json`
`id`, `name`, `mp` (mana cost), `kind` (`DAMAGE HEAL DRAIN POISON CONFUSE BUFF DEFENSE`),
`dice`, `sides`, `bonus`, `damageType`, `range` (0 = self), `radius`
(0 = single tile, >0 = area), `statusTurns` (POISON/CONFUSE duration, or BUFF/DEFENSE
duration in turns), `minDepth`, `minInt` (Intelligence required to study a tome of it).
A `BUFF` spell is self-cast and empowers the caster's melee strikes by
`bonus + INT modifier` for `statusTurns` turns (e.g. Divine Aura). A `DEFENSE`
spell is self-cast and makes the caster fully invulnerable for `statusTurns` turns
(e.g. Shield).
Every spell automatically gets a matching **Tome of _\<name\>_** that drops as
loot (gated by `minDepth`) and is learned by reading it (requires `minInt`).

## `races.json`
`id`, `name`, `str`, `dex`, `int`, `con` (attribute modifiers added to the base
of 10), `moveSpeed` (action-economy movement multiplier; optional, default 1.0;
higher = slower, e.g. Halfling 1.20, Dwarf 1.05, Elf 0.95), `description`. The order
entries appear in the file is the order shown on the race-select screen. Add an
object to define a brand-new playable race; it is discovered automatically at
launch (no recompile). Effective player move cost = class `moveSpeed` × race
`moveSpeed`; it governs movement/kiting, not melee attack speed (that's the weapon).

## `classes.json`
`id`, `name`, `str`, `dex`, `int`, `con` (attribute bonuses), `hpBase`,
`hpPerLevel`, `mpBase`, `mpPerLevel` (mana pool — **every** class has one so it
can cast a spell it learns; a **dedicated** caster is flagged by `isCaster: true`,
which drives the INT-scaled pool, the starting mana potion and the select-screen `*`.
Non-casters (`isCaster: false`) get a small **flat** pool from `mpBase`/`mpPerLevel`
with no INT scaling — keep these low, ~1/level), `isCaster` (bool; optional — if
omitted it defaults to whether `spells` is non-empty), `weapon` and `armor`
(starting-gear ids), `spells` (array of starting spell ids, may be empty), `levelUpStat` (`STR DEX INT CON` — the
attribute raised every other level; optional, defaults to `STR`), `prefersRanged`
(bool, optional — a non-caster that still favours a bow for kiting, e.g. the
Ranger), `moveSpeed` and `spellSpeed` (action-economy time a move / general action
and a spell cast cost; optional, default 1.0; higher = slower), `description`. File
order is the class-select screen order. Add an object to define a brand-new
playable class; it is discovered automatically at launch.

## Action economy (speeds)
Every action costs *time* equal to a speed value (≈1.0). Player **movement and
general actions** use the class `moveSpeed`, **spells** use the class `spellSpeed`,
and **attacks** use the equipped weapon's `speed`. Monsters use their `moveSpeed`
and `attackSpeed`. The game advances each engaged monster until it has spent as
much time as the player, so a **lower** speed number acts more often and a
**higher** one acts less often (a 1.5-speed bow lets a 1.0-speed monster act
roughly 1.5× as often between the archer's shots).

## Notes
- `damageType`, `slot`, `effect`, `kind`, `levelUpStat` values must match the names above exactly.
- A class's `weapon`/`armor`/`spells` reference ids in the item and spell files —
  if you remove an id a class relies on (e.g. `longsword`, `robe`, `firebolt`),
  that class will fail to start. Keep those, or update the referenced ids.
- Numbers may be integers; booleans are `true`/`false`.
