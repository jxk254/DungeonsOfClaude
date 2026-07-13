# Balance tuning notes

How the game is balanced, what levers exist, and how far to trust the numbers.
The raw per-combo results live in [`balance-report.txt`](balance-report.txt);
regenerate both by running `mvn test` (75 race×class combos × 1,000 runs each).

## Goal

**Viable builds ~20% win rate; mismatches may do much worse.** A "viable build"
is a race/class pairing that matches the class's identity (a brute-race Knight, an
Elf caster, a Halfling skirmisher). A mismatch (Orc Mage, Dwarf Ranger, Elf
Barbarian) *should* be weak — that's intended, not a bug.

## Where balance lives

All race/class/item/spell numbers are **data-driven JSON** (`data/*.json`); no
recompile is needed to retune — edit the JSON and re-run `mvn test`. The main
levers, roughly in order of impact:

- **Weapon `speed`** — attack action cost. Compressed, perception-preserving curve:
  daggers ~0.8, one-handers 1.0, thrown/2H-melee ~1.2, heavy 2H ~1.3, bows 1.45–1.5
  (higher = slower = the enemy gets more turns per swing).
- **Class `spellSpeed`** — cast action cost (weak casters cast faster, e.g. 0.8).
- **Racial `moveSpeed`** — movement/kiting cost (Elf fast 0.95, Dwarf slow 1.05,
  Halfling slowed to **1.20** to rein in its kiting dominance). Effective player move
  = class × race. **Does not affect melee attack tempo** (that's weapon speed) — only
  movement/kiting, so it hits kiting archers/casters hard but barely touches melee
  skirmishers (e.g. Halfling Rogue, whose wins come from dagger tempo, is unmoved).
- **Class HP** (`hpBase`/`hpPerLevel`) — survivability. Scales with CON, so HP
  buffs self-target the sturdy/brute races (the natural melee fit).
- **Spells / kits** — a class's identity spells. New kinds added for holy/arcane
  identity: `BUFF` (Divine Aura — melee empowerment) and `DEFENSE` (Shield — turns
  of invulnerability). Decoupling shared spells (Cleric got `guiding_bolt` instead
  of the Paladin's `smite`) lets each class tune independently.
- **Stats** (STR/DEX/INT/CON) — coarse, and **modifiers step every 2 points**, so a
  ±1 change is often a no-op; prefer ±2 or the finer speed/HP levers.

## Current picture (see `balance-report.txt` for exact numbers)

Numbers below are from the latest 1,000-runs-per-combo sim (regenerate with
`mvn test`), reflecting Halfling `moveSpeed` 1.20, the ~10% healing/curing-potion
thinning, universal spellcasting, and the unified spell resolution (which correctly
values poison AoE — see below). Overall mean holds ~99 with the top end around ~25%
and no runaway outlier.

- **Spread.** Overall **mean ~99 wins/1000 (10%)**, **median ~85 (9%)**. Viable
  builds range roughly **10–25%**; mismatches trail off toward zero.
- **Every class is viable on its best race** — ceilings run from **Druid ~149 (Elf,
  15%)** up to **Rogue ~256 (Halfling, 26%)**. Class homes: Assassin ~228 (Elf),
  Barbarian ~192 (Dwarf), Bard ~231 (Human), Cleric ~149 (Elf), Knight ~199 (Dwarf),
  Mage ~181 (Elf), Monk ~170 (Halfling), Necromancer ~167 (Elf), Paladin ~177
  (Dwarf), Ranger ~221 (Halfling), Sorcerer ~174 (Elf), Warlock ~184 (Elf), Warrior
  ~189 (Dwarf).
- **Every race has a strong best combo** (~19–26%): Dwarf Knight/Barbarian ~192–199,
  Elf Assassin 228, Halfling Rogue 256, Human Bard 231, Orc Knight 189. The top few
  cluster at 221–256; no single dominant outlier.
- **Identity homes hold:** brutes (Dwarf/Orc) → Knight / Barbarian / Warrior
  (~174–199); Elf → casters + venom (Assassin 228, Warlock 184, Mage 181, Sorcerer
  174, Necromancer 167); Halfling → nimble skirmishers (Rogue 256, Ranger 221, Monk
  170); Human → flexible generalist (Bard 231, Assassin/Monk ~152–165).
- **Poison AoE now valued correctly:** unifying spell resolution lifted Elf Assassin
  (~188→228) and Elf Warlock (~162→184) because Poison Cloud's damage-over-time is
  now modeled on every foe caught in the blast, as it always was in the real game.
- **Distribution:** ~5 of 75 combos exceed 200 (>20%), ~34 land in the 80–200
  (8–20%) band, ~36 fall below 80 — those are the intended race/class mismatches.
- **One zero-win combo:** Dwarf Ranger (0) — the worst possible fit (Dwarf DEX −2
  guts the bow archer). The next-weakest are the same kind of hard mismatch (Orc
  Druid 2, Orc Warlock 3, Orc Sorcerer 4, Orc Ranger 6). Left as-is by design.

## How faithful is the sim? (accuracy caveats)

The sim is a **reasonable model for *relative* balance, not a precise absolute
win-rate predictor.** What's exact vs. simplified:

**Faithful (shares real engine code):** combat (`Combat.attack` — hit/crit/damage/
on-hit traits/Divine Aura/Shield), **spell effects** (`SpellResolver.applyToTarget`
— the damage/drain-heal/poison/confuse math is single-sourced with the game, so
they can't drift), the action economy (speed clocks), XP/leveling,
25%-rest-between-floors, stat→derived math, spell-power (`+max(0, INT mod)`).
The sim builds its loadout and mana from the **real generator/`Player`/`Equipment`**,
so several recent rules are reflected automatically:
- **Potion thinning** (~10% fewer healing/curing potions) flows through because the
  sim counts the potions the real `DungeonGenerator` places on each floor.
- **2H-weapon / shield exclusion** — the sim's `equipBestWeapon` drops the shield
  when the chosen weapon is two-handed (and `totalDefense` guards), so it never
  counts both, matching the game's "one unequips the other" rule.
- **Universal casting** — any class casts the utility spells it has learned and can
  afford: emergency **heal**, melee **buff** (Divine Aura), and defensive **ward**
  (Shield). Non-casters now have a small mana pool, so a martial who learns a heal
  tome will self-heal in the sim just as in play.

**Simplified (deliberate) — watch these when reading results:**
- **Non-casters stay weapon-first for *damage*.** Only dedicated casters
  (`isCaster`) kite-and-blast with damage spells; a martial's weapon out-DPSes a
  spell dabbled from its tiny pool, so the sim doesn't have non-casters cast for
  raw damage (they still use heal/buff/ward). This matches rational play and the
  earlier Ranger lesson (the bow beats a weak spell).
- **Kiting** is modelled as free shots while one melee monster closes (≈`4–8 /
  moveSpeed`, +12% chance it lands a hit), engaging monsters one at a time. This
  assumes clean 1v1 approaches and so **slightly favours ranged/kiting builds** over
  what packs/corridors allow in real play.
- **Potions** are a *free* emergency quaff at a flat 30 HP (real game: they cost a
  turn and heal the potion's own magnitude, 15/25/40) — but the *count* is now the
  real (thinned) number found on the floor. This **slightly favours
  melee/potion-reliant builds** — partially cancelling the kiting bias.
- **Unmodelled consumables:** the sim only uses heal/mana potions; it ignores
  stat/XP-boost potions and offensive scrolls (fireball/lightning/fear/torment).
  Real players are a bit stronger than the sim shows — but ~uniformly, so relative
  ranking is largely unaffected.
- **Poison spells** now apply their poison status via `SpellResolver` and it ticks
  during the target's own duel, so Poison Cloud is **valued correctly** (this lifted
  Elf Assassin ~188→228 and Elf Warlock ~162→184 when spell resolution was unified —
  they were previously undervalued). The remaining simplification: poison only ticks
  while that monster is the one being fought, not continuously across a pack.
- **AoE** hits a fixed target + `radius×2` extra foes, each taking the **full**
  per-target effect (damage, and now drain-heal / poison too, matching the game's
  `resolveSpell`). Real game: everyone within the radius of the aim tile — so the
  sim's fixed splash count still abstracts away clustering.
- **Player confusion** from CONFUSE monsters is ignored (sim slightly over-rates
  survival against them).
- The sim assumes an **aggressive full-clear** of every floor (max XP, max risk); a
  rush-the-stairs player would level slower but fight less.
