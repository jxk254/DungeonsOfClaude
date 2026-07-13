package com.roguelike.sim;

import com.roguelike.combat.Combat;
import com.roguelike.combat.SpellResolver;
import com.roguelike.entity.CharClass;
import com.roguelike.entity.Monster;
import com.roguelike.entity.Player;
import com.roguelike.entity.Race;
import com.roguelike.game.Game;
import com.roguelike.game.MessageLog;
import com.roguelike.item.Armor;
import com.roguelike.item.Consumable;
import com.roguelike.item.Item;
import com.roguelike.item.Tome;
import com.roguelike.item.Trinket;
import com.roguelike.item.Weapon;
import com.roguelike.magic.Spell;
import com.roguelike.magic.SpellBook;
import com.roguelike.map.DungeonGenerator;
import com.roguelike.map.Level;
import com.roguelike.util.RNG;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Headless Monte-Carlo simulation of the dungeon for every race x class combo.
 *
 * <p>Each simulated run: the character fully clears every floor (fighting all
 * monsters and picking up loot), equips the best weapon/armour/jewellery it
 * finds, learns spell tomes it qualifies for, and casts learned heal/buff/ward
 * spells regardless of class (any class can now cast — non-casters have a small
 * mana pool), quaffs healing/mana potions when low, and descends until it dies
 * or defeats the final boss on floor 10.
 *
 * <p>Combat is resolved by the <em>real</em> engine ({@link Combat#attack}) rather
 * than a copy, and engagements are driven by the game's <b>action economy</b>: each
 * side acts on a clock advanced by its speed (player move/spell speed, weapon speed,
 * monster move/attack speed), so a faster actor gets more turns — exactly as in the
 * played game. A throwaway {@link MessageLog} (actually {@code null}) means no
 * message strings are built, keeping the headless run fast.
 *
 * <p>Nothing is rendered; combos run in parallel for speed. Run count per combo
 * is {@value #DEFAULT_RUNS} by default, overridable with {@code -Dsim.runs=N}.
 */
class DungeonSimulationTest {

    private static final int DEFAULT_RUNS = 1000;
    private static final int MAX_DEPTH = 10;
    private static final int MAP_W = Game.MAP_WIDTH;
    private static final int MAP_H = Game.MAP_HEIGHT;
    /** Safety cap on individual actions in one duel (each side's attack is one action). */
    private static final int DUEL_ACTION_CAP = 4000;
    /** A spellcaster with at least this much STR fights in melee (e.g. the Paladin)
     *  instead of kiting; weaker-armed casters keep their distance. */
    private static final int MELEE_CASTER_MIN_STR = 3;
    /** No message log in the sim: Combat.attack accepts null and skips string-building. */
    private static final MessageLog NO_LOG = null;

    @Test
    void simulateAllRaceClassCombos() {
        int runs = Integer.getInteger("sim.runs", DEFAULT_RUNS);

        List<Combo> combos = new ArrayList<>();
        for (Race race : Race.all()) {
            for (CharClass cc : CharClass.all()) {
                combos.add(new Combo(race, cc));
            }
        }

        long start = System.nanoTime();
        List<ComboResult> results = combos.parallelStream()
                .map(c -> simulateCombo(c, runs))
                .toList();
        double seconds = (System.nanoTime() - start) / 1e9;

        report(results, runs, seconds);

        // Sanity assertions.
        assertEquals(combos.size(), results.size(), "one result per combo");
        long totalRuns = results.stream().mapToLong(r -> r.runs).sum();
        assertEquals((long) combos.size() * runs, totalRuns, "every run accounted for");
        assertTrue(results.stream().anyMatch(r -> r.deepestFloorSum > r.runs),
                "characters should make progress beyond floor 1 on average");
    }

    // ================= simulation =================
    private ComboResult simulateCombo(Combo combo, int runs) {
        ComboResult r = new ComboResult(combo);
        for (int i = 0; i < runs; i++) {
            runOne(combo, r);
        }
        return r;
    }

    private void runOne(Combo combo, ComboResult r) {
        Player p = new Player("Sim", combo.race, combo.cc);
        SimState st = new SimState();
        st.ownedWeapons.add(p.getEquipment().getWeapon());
        for (Item it : p.getInventory().items()) countConsumable(it, st);

        boolean won = false;
        int deathFloor = 0;
        int deepest = 0;

        for (int depth = 1; depth <= MAX_DEPTH; depth++) {
            deepest = depth;
            Level level = DungeonGenerator.generate(MAP_W, MAP_H, depth);
            equipFromFloor(p, level, st);

            boolean died = false;
            List<Monster> foes = new ArrayList<>(level.monsters());
            for (Monster m : foes) {
                if (!m.isAlive()) continue; // may have been caught in an earlier area-effect blast
                boolean killed = engage(p, m, st, foes, r, depth);
                if (killed) slay(p, m, r, depth);
                if (!p.isAlive()) { died = true; break; }
            }

            if (died) { deathFloor = depth; break; }
            if (depth == MAX_DEPTH) { won = true; break; }
            p.restBetweenLevels();
        }

        r.runs++;
        r.deepestFloorSum += deepest;
        if (won) {
            r.wins++;
            r.winWeapons.merge(p.getEquipment().getWeapon().getName(), 1, Integer::sum);
        } else {
            r.deaths++;
            r.deathFloorSum += deathFloor;
        }
    }

    /**
     * Full engagement, resolved on the game's action economy. First an optional
     * kiting phase (free ranged fire while a melee monster closes the gap), then a
     * melee phase where both trade blows. Each side acts whenever its clock is not
     * ahead of the other's, and each action advances that clock by its speed, so a
     * faster actor (lower speed) gets more turns — a slow bow lets a quick monster
     * strike more often. Combat itself is the real {@link Combat#attack}. Returns
     * true if the monster was slain and the player still lives.
     */
    private boolean engage(Player p, Monster m, SimState st, List<Monster> foes, ComboResult r, int depth) {
        // "caster" = a DEDICATED caster (kite-and-blast playstyle). Utility casting
        // (heal / melee buff / defensive ward) is open to any class that has learned
        // the spell and has the mana — non-casters dabble but stay weapon-first.
        boolean caster = p.getCharClass().isSpellcaster();
        double pClock = 0, mClock = 0;

        // Kiting: fire while a melee monster crosses the gap. Ranged monsters shoot
        // back from afar, so there is no free window against them.
        // Anyone holding a ranged weapon kites; a spell-kiter does too, but a melee
        // holy warrior (Paladin, STR>=3) wades straight in even with damage spells.
        boolean canKite = !m.isRanged() && (p.usesRangedWeapon()
                || (caster && hasAnyDamageSpell(p) && p.getCharClass().strBonus < MELEE_CASTER_MIN_STR));
        if (canKite) {
            // A faster-moving hero backpedals more effectively, so the monster must
            // cover more ground under fire (more free shots); a slow hero, fewer.
            int steps = (int) Math.round(RNG.between(4, 7) / p.moveSpeed());
            while (steps > 0 && m.isAlive() && p.isAlive()) {
                if (pClock <= mClock) {
                    double cost = playerAction(p, m, st, foes, r, depth, true);
                    if (cost <= 0) break; // can only melee -> let it close, then melee
                    pClock += cost;
                    p.tickStatuses();
                    quaffIfLow(p, st);
                    // Imperfect kite: terrain/other foes occasionally let it snatch a blow.
                    if (RNG.chance(0.12)) Combat.attack(m, p, NO_LOG);
                } else {
                    mClock += m.moveSpeed(); // one closing step
                    steps--;
                }
            }
        }

        // Melee: adjacent, trading blows by the economy.
        int guard = 0;
        while (m.isAlive() && p.isAlive() && guard++ < DUEL_ACTION_CAP) {
            if (pClock <= mClock) {
                pClock += playerAction(p, m, st, foes, r, depth, false);
                p.tickStatuses();
                quaffIfLow(p, st);
            } else {
                Combat.attack(m, p, NO_LOG);
                mClock += m.attackSpeed();
                m.tickStatuses();
            }
        }
        return !m.isAlive() && p.isAlive();
    }

    /**
     * The hero takes one action and returns its action-time cost. Priority:
     * emergency heal (spell, else potion) when badly hurt, then a damage spell,
     * then a weapon strike. Healing and quaffing cost the turn just like in the
     * game, so sustain trades against offense. In ranged mode returns 0 when the
     * hero can only melee, so the caller lets the monster close in.
     */
    private double playerAction(Player p, Monster m, SimState st, List<Monster> foes,
                                ComboResult r, int depth, boolean ranged) {
        boolean caster = p.getCharClass().isSpellcaster();

        // Emergency self-heal spends the whole turn, trading offence for sustain.
        // Open to ANY class that has learned a heal spell and has the mana (non-casters
        // now carry a small pool); potions are a separate free quaff used only when no
        // heal can be cast, so the two never double-dip.
        if (p.getHp() < p.getMaxHp() * 0.4) {
            Spell h = bestAffordableHeal(p);
            if (h != null) {
                p.spendMana(h.mpCost);
                p.heal(h.roll() + Math.max(0, Player.statMod(p.effIntelligence())));
                return p.spellSpeed();
            }
        }

        // Melee fighter (holding a melee weapon): keep a melee empowerment up, then wade in.
        if (!p.usesRangedWeapon() && p.getWeaponBuffTurns() == 0) {
            Spell b = affordableBuff(p);
            if (b != null) {
                p.spendMana(b.mpCost);
                p.applyWeaponBuff(b.bonus + Math.max(0, Player.statMod(p.effIntelligence())), b.statusTurns);
                return p.spellSpeed();
            }
        }

        // Toe-to-toe, keep a defensive ward (e.g. Shield) up if one has been learned
        // and can be afforded — any class, not just dedicated casters.
        if (!ranged && !p.isInvulnerable()) {
            Spell d = affordableDefense(p);
            if (d != null) {
                p.spendMana(d.mpCost);
                p.applyInvulnerability(d.statusTurns);
                return p.spellSpeed();
            }
        }

        // Dedicated ranged-style caster: blast with the best damage spell (top up mana
        // first). Non-casters stay weapon-first on purpose — a martial's weapon out-DPSes
        // a spell dabbled from a tiny mana pool, so they never cast for raw damage.
        if (caster && prefersRangedStyle(p) && hasAnyDamageSpell(p)) {
            if (!hasAffordableDamageSpell(p) && st.manaPotions > 0) { p.restoreMana(25); st.manaPotions--; }
            if (castDamageSpell(p, m, foes, r, depth)) return p.spellSpeed();
        }

        // Otherwise a weapon strike; at range only if a ranged weapon is held.
        if (ranged && !p.usesRangedWeapon()) return 0;
        Combat.attack(p, m, NO_LOG);
        return weaponCost(p);
    }

    /** A BUFF-kind spell (e.g. Divine Aura) the player currently has mana for, or null. */
    private Spell affordableBuff(Player p) {
        for (Spell s : p.getSpells()) {
            if (s.kind == Spell.Kind.BUFF && p.getMp() >= s.mpCost) return s;
        }
        return null;
    }

    /** A DEFENSE-kind spell (e.g. Shield) the player currently has mana for, or null. */
    private Spell affordableDefense(Player p) {
        for (Spell s : p.getSpells()) {
            if (s.kind == Spell.Kind.DEFENSE && p.getMp() >= s.mpCost) return s;
        }
        return null;
    }

    /** The equipped weapon's attack cost in action-economy units; 1.0 if unarmed. */
    private double weaponCost(Player p) {
        Weapon w = p.getEquipment().getWeapon();
        return w != null ? w.getSpeed() : 1.0;
    }

    /**
     * Free emergency potion quaff, but only for a hero who cannot cast a heal right
     * now (no heal spell, or out of mana). Casters instead spend a turn on their
     * heal spell (in {@link #playerAction}); this keeps the two from double-dipping.
     */
    private void quaffIfLow(Player p, SimState st) {
        if (p.isAlive() && p.getHp() < p.getMaxHp() * 0.4
                && st.healPotions > 0 && bestAffordableHeal(p) == null) {
            p.heal(30);
            st.healPotions--;
        }
    }

    /** The strongest HEAL-kind spell the player currently has mana for, or null. */
    private Spell bestAffordableHeal(Player p) {
        Spell best = null;
        double bestAvg = -1;
        for (Spell s : p.getSpells()) {
            if (s.kind != Spell.Kind.HEAL || p.getMp() < s.mpCost) continue;
            double avg = s.diceCount * (s.diceSides + 1) / 2.0 + s.bonus;
            if (avg > bestAvg) { bestAvg = avg; best = s; }
        }
        return best;
    }

    private void slay(Player p, Monster m, ComboResult r, int depth) {
        r.recordKill(depth, m.getName());
        p.gainXp(m.getXpReward()); // level up as in the real game (raises HP/MP/stats)
    }

    private boolean hasAnyDamageSpell(Player p) {
        for (Spell s : p.getSpells()) if (isDamageSpell(s)) return true;
        return false;
    }

    private boolean hasAffordableDamageSpell(Player p) {
        for (Spell s : p.getSpells()) if (isDamageSpell(s) && p.getMp() >= s.mpCost) return true;
        return false;
    }

    private static boolean isDamageSpell(Spell s) {
        return s.kind == Spell.Kind.DAMAGE || s.kind == Spell.Kind.DRAIN || s.kind == Spell.Kind.POISON;
    }

    private boolean castDamageSpell(Player p, Monster target, List<Monster> foes, ComboResult r, int depth) {
        // Prefer an affordable AoE spell (crowd clear); otherwise the hardest-hitting single-target one.
        Spell best = null;
        double bestScore = -1;
        for (Spell s : p.getSpells()) {
            if (!isDamageSpell(s) || p.getMp() < s.mpCost) continue;
            double avg = s.diceCount * (s.diceSides + 1) / 2.0 + s.bonus;
            double score = avg + (s.isAreaEffect() ? 50 : 0); // value area effects highly
            if (score > bestScore) { bestScore = score; best = s; }
        }
        if (best == null) return false;

        p.spendMana(best.mpCost);
        // Effect math is single-sourced in SpellResolver (shared with the game), so the
        // sim can't drift from real play. The main target's death is handled by the caller.
        SpellResolver.applyToTarget(p, best, target);

        // Area-of-effect spells splash onto a few other nearby foes — the caster's
        // hallmark, but not a floor-wipe. Each caught foe takes the full per-target
        // effect (so an AoE drain heals per foe, a poison cloud poisons them all),
        // matching how the game's resolveSpell handles everyone in the blast.
        if (best.isAreaEffect()) {
            int splashes = best.radius * 2; // radius 1 -> 2 extra foes, radius 2 -> 4
            for (Monster o : foes) {
                if (splashes <= 0) break;
                if (o == target || !o.isAlive()) continue;
                SpellResolver.applyToTarget(p, best, o);
                if (!o.isAlive()) slay(p, o, r, depth);
                splashes--;
            }
        }
        return true;
    }

    // ================= loadout =================
    private void equipFromFloor(Player p, Level level, SimState st) {
        for (int y = 0; y < level.height; y++) {
            for (int x = 0; x < level.width; x++) {
                Item it = level.itemAt(x, y);
                if (it == null) continue;
                if (it instanceof Weapon w) {
                    st.ownedWeapons.add(w);
                } else if (it instanceof Armor a) {
                    equipArmorIfBetter(p, a);
                } else if (it instanceof Trinket t) {
                    equipTrinketIfSlotFree(p, t);
                } else if (it instanceof Tome tome) {
                    Spell s = SpellBook.get(tome.getSpellId());
                    if (p.effIntelligence() >= s.minInt && !p.knowsSpell(s)) p.learnSpell(s);
                } else if (it instanceof Consumable c) {
                    countConsumable(c, st);
                }
            }
        }
        equipBestWeapon(p, st);
        p.refreshEquipmentBonuses();
    }

    /**
     * Does this hero fight at range (kiting) rather than in melee? Rangers and most
     * casters do; but a strong-armed holy warrior (Paladin, STR>=3) wades in with a
     * melee weapon and leans on melee buffs like Divine Aura.
     */
    private boolean prefersRangedStyle(Player p) {
        CharClass c = p.getCharClass();
        return c.prefersRanged || (c.isSpellcaster() && c.strBonus < MELEE_CASTER_MIN_STR);
    }

    private void equipBestWeapon(Player p, SimState st) {
        // Ranged-style heroes want a ranged weapon so they can kite; melee-style
        // heroes (incl. the Paladin) take the best one they can swing. Weapons are
        // ranked by damage-per-action-time (not raw damage), so a slow heavy weapon
        // must out-hit a fast one to win the slot — matching how a player weighs it.
        boolean prefersRanged = prefersRangedStyle(p);
        Weapon best = null;
        double bestScore = -1;
        for (Weapon w : st.ownedWeapons) {
            int mod = w.isRanged() ? Player.statMod(p.effDexterity()) : Player.statMod(p.effStrength());
            double dps = (w.averageDamage() + mod) / w.getSpeed();
            double score = dps + (prefersRanged && w.isRanged() ? 100 : 0); // range is worth kiting for
            if (score > bestScore) { bestScore = score; best = w; }
        }
        if (best != null) {
            p.getEquipment().equip(best);
            if (best.isTwoHanded()) p.getEquipment().unequipShield();
        }
    }

    private void equipArmorIfBetter(Player p, Armor a) {
        var eq = p.getEquipment();
        Armor cur = switch (a.getSlot()) {
            case BODY -> eq.getBody();
            case SHIELD -> eq.getShield();
            case HELMET -> eq.getHelmet();
            case GLOVES -> eq.getGloves();
            case BOOTS -> eq.getBoots();
            case CLOAK -> eq.getCloak();
        };
        if (cur == null || a.getDefense() > cur.getDefense()) eq.equip(a);
    }

    private void equipTrinketIfSlotFree(Player p, Trinket t) {
        var eq = p.getEquipment();
        if (t.getSlot() == Trinket.Slot.AMULET) {
            if (eq.getAmulet() == null) eq.equip(t);
        } else if (eq.getRing1() == null || eq.getRing2() == null) {
            eq.equip(t);
        }
    }

    private void countConsumable(Item it, SimState st) {
        if (it instanceof Consumable c) {
            switch (c.getEffect()) {
                case HEAL, FULL_HEAL -> st.healPotions++;
                case RESTORE_MANA -> st.manaPotions++;
                default -> { }
            }
        }
    }

    // ================= report =================
    private void report(List<ComboResult> results, int runs, double seconds) {
        // Global per-floor kill tallies (item 4).
        Map<Integer, Map<String, Integer>> globalKills = new HashMap<>();
        for (ComboResult r : results) {
            r.killsByFloor.forEach((floor, kills) ->
                    kills.forEach((mon, n) ->
                            globalKills.computeIfAbsent(floor, k -> new HashMap<>()).merge(mon, n, Integer::sum)));
        }

        StringBuilder sb = new StringBuilder();
        sb.append("\n============================================================================\n");
        sb.append(String.format("DUNGEON SIMULATION - %d race/class combos x %,d runs = %,d total (%.1fs)%n",
                results.size(), runs, (long) results.size() * runs, seconds));
        sb.append("============================================================================\n");
        sb.append(String.format("%-9s %-12s %10s %8s   %-24s%n",
                "RACE", "CLASS", "avgDeath", "wins", "top winning weapon"));
        sb.append("----------------------------------------------------------------------------\n");

        results.stream()
                .sorted(Comparator.comparing((ComboResult r) -> r.combo.race.displayName)
                        .thenComparing(r -> r.combo.cc.displayName))
                .forEach(r -> {
                    String avgDeath = r.deaths == 0 ? "n/a"
                            : String.format("%.2f", (double) r.deathFloorSum / r.deaths);
                    sb.append(String.format("%-9s %-12s %10s %8d   %-24s%n",
                            r.combo.race.displayName, r.combo.cc.displayName,
                            avgDeath, r.wins, topWinningWeapon(r)));
                });

        sb.append("\nMonster with the most kills per floor (all combos combined):\n");
        sb.append("----------------------------------------------------------------------------\n");
        for (int floor = 1; floor <= MAX_DEPTH; floor++) {
            Map<String, Integer> fk = globalKills.get(floor);
            if (fk == null || fk.isEmpty()) {
                sb.append(String.format("  Floor %-2d : (never reached)%n", floor));
                continue;
            }
            long total = fk.values().stream().mapToLong(Integer::longValue).sum();
            Map.Entry<String, Integer> top = fk.entrySet().stream()
                    .max(Map.Entry.comparingByValue()).orElseThrow();
            sb.append(String.format("  Floor %-2d : %-20s %5.1f%%  (%,d of %,d kills)%n",
                    floor, top.getKey(), 100.0 * top.getValue() / total, top.getValue(), total));
        }
        sb.append("============================================================================\n");

        System.out.println(sb);
    }

    private String topWinningWeapon(ComboResult r) {
        if (r.wins == 0) return "n/a (no wins)";
        Map.Entry<String, Integer> top = r.winWeapons.entrySet().stream()
                .max(Map.Entry.comparingByValue()).orElseThrow();
        return top.getKey() + " (" + top.getValue() + ")";
    }

    // ================= data holders =================
    private record Combo(Race race, CharClass cc) {}

    private static final class ComboResult {
        final Combo combo;
        int runs;
        int deaths;
        int wins;
        long deathFloorSum;   // summed over runs that died
        long deepestFloorSum; // summed over all runs
        final Map<String, Integer> winWeapons = new HashMap<>();
        final Map<Integer, Map<String, Integer>> killsByFloor = new HashMap<>();

        ComboResult(Combo combo) { this.combo = combo; }

        void recordKill(int floor, String monster) {
            killsByFloor.computeIfAbsent(floor, k -> new HashMap<>()).merge(monster, 1, Integer::sum);
        }
    }

    private static final class SimState {
        int healPotions;
        int manaPotions;
        final List<Weapon> ownedWeapons = new ArrayList<>();
    }
}
