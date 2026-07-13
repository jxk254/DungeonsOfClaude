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
thinning, and universal spellcasting. The potion thinning cooled the whole field
by ~10–15 wins (fewer emergency quaffs), most visibly on the potion-reliant brute
melee builds; the top end still lands around ~25% with no runaway outlier.

- **Spread.** Overall **mean ~98 wins/1000 (10%)**, **median ~88 (9%)**. Viable
  builds range roughly **10–25%**; mismatches trail off toward zero.
- **Every class is viable on its best race** — ceilings run from **Druid ~138 (Elf,
  14%)** up to **Rogue ~254 (Halfling, 25%)**. Class homes: Assassin ~188 (Elf/Dwarf),
  Barbarian ~188 (Dwarf), Bard ~252 (Human), Cleric ~147 (Elf), Knight ~196 (Dwarf),
  Mage ~167 (Elf), Monk ~182 (Halfling), Necromancer ~167 (Elf), Paladin ~202
  (Dwarf), Ranger ~200 (Halfling), Sorcerer ~181 (Elf), Warlock ~162 (Elf), Warrior
  ~205 (Dwarf).
- **Every race has a strong best combo** (~18–25%): Dwarf Warrior 205, Elf Bard 228,
  Halfling Rogue 254, Human Bard 252, Orc Barbarian 185. The top four cluster at
  205–254; no single dominant outlier.
- **Identity homes hold:** brutes (Dwarf/Orc) → Warrior / Paladin / Knight /
  Barbarian (~171–205); Elf → casters (Mage/Sorcerer/Necromancer/Warlock 162–181);
  Halfling → nimble skirmishers (Rogue 254, Ranger 200, Monk 182, Assassin 160);
  Human → flexible generalist (Bard 252, Monk 160).
- **Distribution:** ~5 of 75 combos exceed 200 (>20%), ~34 land in the 80–200
  (8–20%) band, ~36 fall below 80 — those are the intended race/class mismatches.
- **One zero-win combo:** Dwarf Ranger (0) — the worst possible fit (Dwarf DEX −2
  guts the bow archer). The next-weakest are the same kind of hard mismatch (Orc
  Druid 2, Orc Warlock 3, Orc Sorcerer 4, Orc Ranger 6). Left as-is by design.

## How faithful is the sim? (accuracy caveats)

The sim is a **reasonable model for *relative* balance, not a precise absolute
win-rate predictor.** What's exact vs. simplified:

**Faithful (shares real engine code):** combat (`Combat.attack` — hit/crit/damage/
on-hit traits/Divine Aura/Shield), the action economy (speed clocks), XP/leveling,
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
- **Poison spells** deal only their immediate damage in the sim (the damage-over-
  time is dropped), so Poison Cloud / Cloudkill are **undervalued** — Assassin/
  Warlock are probably a touch stronger in real play.
- **AoE** hits a fixed target + `radius×2` extra foes at full damage (real game:
  everyone within the radius of the aim tile — depends on clustering).
- **Player confusion** from CONFUSE monsters is ignored (sim slightly over-rates
  survival against them).
- The sim assumes an **aggressive full-clear** of every floor (max XP, max risk); a
  rush-the-stairs player would level slower but fight less.
