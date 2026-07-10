package com.roguelike.sim;

import com.roguelike.entity.CharClass;
import com.roguelike.entity.Monster;
import com.roguelike.entity.Player;
import com.roguelike.entity.Race;
import com.roguelike.game.Game;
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
 * finds, learns spell tomes it qualifies for, quaffs healing/mana potions when
 * low, and descends until it dies or defeats the final boss on floor 10.
 *
 * <p>Nothing is rendered; combos run in parallel for speed. Run count per combo
 * is {@value #DEFAULT_RUNS} by default, overridable with {@code -Dsim.runs=N}.
 */
class DungeonSimulationTest {

    private static final int DEFAULT_RUNS = 1000;
    private static final int MAX_DEPTH = 10;
    private static final int MAP_W = Game.MAP_WIDTH;
    private static final int MAP_H = Game.MAP_HEIGHT;
    private static final int DUEL_ROUND_CAP = 2000;

    @Test
    void simulateAllRaceClassCombos() {
        int runs = Integer.getInteger("sim.runs", DEFAULT_RUNS);

        List<Combo> combos = new ArrayList<>();
        for (Race race : Race.values()) {
            for (CharClass cc : CharClass.values()) {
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
     * Full engagement: a ranged "kiting" phase (spell/bow attacks while the
     * monster closes the distance) followed by a melee phase once it reaches
     * you. Returns true if the monster was slain and the player still lives.
     */
    private boolean engage(Player p, Monster m, SimState st, List<Monster> foes, ComboResult r, int depth) {
        // Ranged monsters shoot back from afar, so there is no free kiting window
        // against them — go straight to the trading loop.
        if (!m.isRanged()) {
            int free = kiteRounds(p);
            for (int i = 0; i < free && m.isAlive() && p.isAlive(); i++) {
                if (!rangedAction(p, m, st, foes, r, depth)) break; // out of spells/ammo -> let it close
                // Imperfect kite: terrain, timing and other monsters occasionally let it land a blow.
                if (RNG.chance(0.18)) resolveAttack(m, p);
                p.tickStatuses();
                m.tickStatuses();
                if (p.isAlive() && p.getHp() < p.getMaxHp() * 0.4 && st.healPotions > 0) {
                    p.heal(30);
                    st.healPotions--;
                }
            }
        }
        return meleeDuel(p, m, st, foes, r, depth);
    }

    /** Toe-to-toe once the monster is adjacent (casters still cast if they can). */
    private boolean meleeDuel(Player p, Monster m, SimState st, List<Monster> foes, ComboResult r, int depth) {
        boolean caster = p.getCharClass().isSpellcaster();
        int rounds = 0;
        while (m.isAlive() && p.isAlive() && rounds++ < DUEL_ROUND_CAP) {
            if (caster && p.getMp() == 0 && st.manaPotions > 0) {
                p.restoreMana(25);
                st.manaPotions--;
            }
            if (!(caster && castDamageSpell(p, m, foes, r, depth))) {
                resolveAttack(p, m);
            }
            if (!m.isAlive()) break;

            resolveAttack(m, p);

            p.tickStatuses();
            m.tickStatuses();

            if (p.isAlive() && p.getHp() < p.getMaxHp() * 0.4 && st.healPotions > 0) {
                p.heal(30);
                st.healPotions--;
            }
        }
        return !m.isAlive() && p.isAlive();
    }

    private void slay(Player p, Monster m, ComboResult r, int depth) {
        r.recordKill(depth, m.getName());
        p.gainXp(m.getXpReward()); // level up as in the real game (raises HP/MP/stats)
    }

    /** How many free ranged rounds this character gets before a melee monster closes. */
    private int kiteRounds(Player p) {
        boolean bow = p.usesRangedWeapon();
        boolean spell = p.getCharClass().isSpellcaster() && hasAnyDamageSpell(p);
        if (!bow && !spell) return 0;                 // pure melee: no kiting
        int base = RNG.between(3, 6);                 // distance the monster must cover
        int bonus = bow ? RNG.between(3, 6)           // a bow has endless ammo -> more backpedalling
                        : RNG.between(1, 4);          // a spell kiter is limited by mana
        return base + bonus;
    }

    /** A single ranged action: cast (topping up mana if needed) or loose an arrow. */
    private boolean rangedAction(Player p, Monster m, SimState st, List<Monster> foes, ComboResult r, int depth) {
        if (p.getCharClass().isSpellcaster() && hasAnyDamageSpell(p)) {
            if (!hasAffordableDamageSpell(p) && st.manaPotions > 0) {
                p.restoreMana(25);
                st.manaPotions--;
            }
            if (castDamageSpell(p, m, foes, r, depth)) return true;
        }
        if (p.usesRangedWeapon()) {
            resolveAttack(p, m);
            return true;
        }
        return false;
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

    /** Faithful to Combat.attack, minus the on-screen messages, for speed. */
    private void resolveAttack(com.roguelike.entity.Entity attacker, com.roguelike.entity.Entity defender) {
        int roll = RNG.roll(1, 20) + attacker.attackPower();
        if (roll < 10 + defender.defensePower()) return; // miss
        boolean crit = (roll - attacker.attackPower()) == 20;
        int dmg = attacker.rollDamage();
        if (crit) dmg *= 2;
        defender.damage(dmg);
        if (!defender.isAlive()) return;

        if (attacker instanceof Monster mon) {
            switch (mon.getTrait()) {
                case POISON -> defender.applyPoison(4);
                case CONFUSE -> { if (RNG.chance(0.4)) defender.applyConfusion(3); }
                case FIRE -> defender.damage(RNG.roll(1, 3));
                default -> { }
            }
        } else if (attacker instanceof Player pl) {
            Weapon w = pl.getEquipment().getWeapon();
            if (w != null && w.getDamageType() == com.roguelike.item.DamageType.POISON) {
                defender.applyPoison(4);
            }
        }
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
        int intBonus = Math.max(0, Player.statMod(p.effIntelligence()));
        int dmg = best.roll() + intBonus;
        target.damage(dmg);
        if (best.kind == Spell.Kind.DRAIN) p.heal(dmg / 2);

        // Area-of-effect spells splash onto a few other nearby foes at reduced
        // damage — the caster's hallmark, but not a floor-wipe.
        if (best.isAreaEffect()) {
            int splashes = best.radius * 2; // radius 1 -> 2 extra foes, radius 2 -> 4
            for (Monster o : foes) {
                if (splashes <= 0) break;
                if (o == target || !o.isAlive()) continue;
                o.damage(best.roll() + intBonus); // full blast damage to caught foes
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

    private void equipBestWeapon(Player p, SimState st) {
        // Rangers and spellcasters want a ranged weapon so they can kite (casters
        // fall back to a bow once mana runs out); everyone else takes raw damage.
        boolean prefersRanged = p.getCharClass() == CharClass.RANGER || p.getCharClass().isSpellcaster();
        Weapon best = null;
        double bestScore = -1;
        for (Weapon w : st.ownedWeapons) {
            int mod = w.isRanged() ? Player.statMod(p.effDexterity()) : Player.statMod(p.effStrength());
            double score = w.averageDamage() + mod;
            if (prefersRanged && w.isRanged()) score += 100; // strongly favour any ranged option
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
                .sorted(Comparator.comparing((ComboResult r) -> r.combo.race.name())
                        .thenComparing(r -> r.combo.cc.name()))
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
