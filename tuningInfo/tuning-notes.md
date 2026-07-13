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
`mvn test`), after Halfling `moveSpeed` was raised to **1.20** to rein in its
kiting dominance. The top end came in nicely — no runaway outlier.

- **Spread.** Overall **mean ~113 wins/1000 (11%)**, **median ~106 (11%)**. Viable
  builds range roughly **11–26%**; mismatches trail off toward zero.
- **Every class is viable on its best race** — ceilings run from **Cleric ~148 (Elf,
  15%)** up to **Rogue ~260 (Halfling, 26%)**. Class homes: Assassin ~221 (Elf),
  Barbarian ~229 (Dwarf), Bard ~249 (Human), Druid ~152 (Elf), Knight ~235 (Dwarf),
  Mage ~190 (Elf), Monk ~186 (Human/Halfling), Necromancer ~200 (Elf), Paladin ~207
  (Dwarf), Ranger ~257 (Halfling), Sorcerer ~211 (Elf), Warlock ~207 (Elf), Warrior
  ~257 (Dwarf).
- **Every race has a strong best combo** (22–26%): Dwarf Warrior 257, Elf Assassin
  221, Halfling Rogue 260, Human Bard 249, Orc Barbarian 222. No single dominant
  outlier — the top four combos cluster at 249–260.
- **Identity homes hold:** brutes (Dwarf/Orc) → Barbarian / Warrior / Knight /
  Paladin (all ~196–257); Elf → casters (Mage/Sorcerer/Necromancer/Warlock cluster
  190–211); Halfling → nimble skirmishers (Rogue 260, Ranger 257, Monk 186, Assassin
  174); Human → flexible generalist (Bard 249, Monk 186).
- **Halfling rebalance:** the `moveSpeed` bump dropped its kiting builds hard
  (Ranger 337→257, Sorcerer ~289→152, Cleric ~205→106) while its melee-tempo Rogue
  (260) barely moved — exactly the intended selectivity of the move-speed lever.
- **Distribution:** ~14 of 75 combos exceed 200 (>20%), ~26 land in the 80–200
  (8–20%) band, ~35 fall below 80 — those are the intended race/class mismatches.
- **No zero-win combos.** The weakest are hard mismatches: Dwarf Ranger 2, Orc
  Druid 4, Orc Warlock 5, Orc/Dwarf casters and Dwarf/Orc Ranger in the low teens.

## How faithful is the sim? (accuracy caveats)

The sim is a **reasonable model for *relative* balance, not a precise absolute
win-rate predictor.** What's exact vs. simplified:

**Faithful (shares real engine code):** combat (`Combat.attack` — hit/crit/damage/
on-hit traits/Divine Aura/Shield), the action economy (speed clocks), XP/leveling,
25%-rest-between-floors, stat→derived math, spell-power (`+max(0, INT mod)`).

**Simplified (deliberate) — watch these when reading results:**
- **Kiting** is modelled as free shots while one melee monster closes (≈`4–8 /
  moveSpeed`, +12% chance it lands a hit), engaging monsters one at a time. This
  assumes clean 1v1 approaches and so **slightly favours ranged/kiting builds** over
  what packs/corridors allow in real play.
- **Potions** are a *free* emergency quaff at a flat 30 HP (real game: they cost a
  turn and heal the potion's own magnitude, 15/25/40). This **slightly favours
  melee/potion-reliant builds** — partially cancelling the kiting bias.
- **Unmodelled consumables:** the sim only uses heal/mana potions; it ignores
  stat/XP-boost potions and offensive scrolls (fireball/lightning/fear/torment).
  Real players are a bit stronger than the sim shows — but ~uniformly, so relative
  ranking is largely unaffected.
- **Poison spells** deal only their immediate damage in the sim (the damage-over-
  time is dropped), so Poison Cloud / Cloudkill are **undervalued** — Assassin/
  Warlock are probably a touch stronger in real play.
- **AoE** hits a fixed target + `radius×2` extra foes at full damage (real game:
  everyone within the radius of the aim tile — depends on clustering).
- **Player confusion** from CONFUSE monsters is ignored (sim slightly over-rates
  survival against them).
- The sim assumes an **aggressive full-clear** of every floor (max XP, max risk); a
  rush-the-stairs player would level slower but fight less.
