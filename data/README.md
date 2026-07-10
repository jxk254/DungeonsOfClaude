# Game data files (moddable)

These JSON files define the game's **items and spells**. Edit them to add,
remove or tweak content — no code changes or recompiling needed. Changes take
effect the next time you launch the game.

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
`twoHanded` (bool), `value`, `minDepth` (1-10, shallowest floor it can drop on).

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
shallowest floor it may spawn on — keeps dangerous monsters off early floors).
Which monsters appear on which themed floor is still chosen by the level theme,
but a monster is never spawned before its `minDepth`.

## `spells.json`
`id`, `name`, `mp` (mana cost), `kind` (`DAMAGE HEAL DRAIN POISON CONFUSE`),
`dice`, `sides`, `bonus`, `damageType`, `range` (0 = self), `radius`
(0 = single tile, >0 = area), `statusTurns` (for POISON/CONFUSE), `minDepth`,
`minInt` (Intelligence required to study a tome of it).
Every spell automatically gets a matching **Tome of _\<name\>_** that drops as
loot (gated by `minDepth`) and is learned by reading it (requires `minInt`).

## Notes
- `damageType`, `slot`, `effect`, `kind` values must match the names above exactly.
- A class's starting weapon/armour/spells reference ids here — if you remove an
  id a class relies on (e.g. `longsword`, `robe`, `firebolt`), that class will
  fail to start. Keep those, or update the referenced ids in the code.
- Numbers may be integers; booleans are `true`/`false`.
