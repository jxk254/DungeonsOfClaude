package com.roguelike.entity;

import com.roguelike.util.GameData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A playable class. Each defines attribute bonuses, hit/mana progression,
 * starting equipment and a starting spell list (spell ids that resolve against
 * {@link com.roguelike.magic.SpellBook}).
 *
 * <p>Definitions are loaded at runtime from {@code data/classes.json} (see
 * {@link GameData}), so new classes can be added or tweaked without recompiling.
 * The load order in the file is the order shown on the class-select screen.
 */
public final class CharClass {

    /** Which attribute gets the every-other-level bump. */
    public enum LevelStat { STR, DEX, INT, CON }

    private static final Map<String, CharClass> BY_ID = new LinkedHashMap<>();
    private static final List<CharClass> ORDER = new ArrayList<>();

    public final String id;
    public final String displayName;
    public final int strBonus;
    public final int dexBonus;
    public final int intBonus;
    public final int conBonus;
    public final int hpBase;
    public final int hpPerLevel;
    public final int mpBase;
    public final int mpPerLevel;
    public final String startingWeapon;
    public final String startingArmor;
    public final List<String> startingSpells;
    /** True for a dedicated spellcaster (INT-scaled mana, starting mana potion, `*` marker). */
    public final boolean isCaster;
    /** Attribute raised every other level. */
    public final LevelStat levelUpStat;
    /** If true, this class favours a ranged weapon (kiting) even without spells. */
    public final boolean prefersRanged;
    /** Time a move / general action costs, in action-economy units (~1.0). */
    public final double moveSpeed;
    /** Time casting a spell costs, in action-economy units (~1.0). */
    public final double spellSpeed;
    public final String description;

    private CharClass(String id, String displayName, int strBonus, int dexBonus, int intBonus, int conBonus,
                      int hpBase, int hpPerLevel, int mpBase, int mpPerLevel,
                      String startingWeapon, String startingArmor, List<String> startingSpells, boolean isCaster,
                      LevelStat levelUpStat, boolean prefersRanged, double moveSpeed, double spellSpeed,
                      String description) {
        this.id = id;
        this.displayName = displayName;
        this.strBonus = strBonus;
        this.dexBonus = dexBonus;
        this.intBonus = intBonus;
        this.conBonus = conBonus;
        this.hpBase = hpBase;
        this.hpPerLevel = hpPerLevel;
        this.mpBase = mpBase;
        this.mpPerLevel = mpPerLevel;
        this.startingWeapon = startingWeapon;
        this.startingArmor = startingArmor;
        this.startingSpells = startingSpells;
        this.isCaster = isCaster;
        this.levelUpStat = levelUpStat;
        this.prefersRanged = prefersRanged;
        this.moveSpeed = moveSpeed;
        this.spellSpeed = spellSpeed;
        this.description = description;
    }

    static {
        for (Map<String, Object> o : GameData.load("classes")) {
            String id = GameData.str(o, "id");
            LevelStat levelUp = o.containsKey("levelUpStat")
                    ? LevelStat.valueOf(GameData.str(o, "levelUpStat"))
                    : LevelStat.STR;
            boolean prefersRanged = o.containsKey("prefersRanged") && GameData.boolVal(o, "prefersRanged");
            List<String> spells = GameData.strList(o, "spells");
            // Explicit flag; fall back to "starts with spells" for overrides that omit it.
            boolean isCaster = o.containsKey("isCaster")
                    ? GameData.boolVal(o, "isCaster")
                    : !spells.isEmpty();
            CharClass cc = new CharClass(
                    id, GameData.str(o, "name"),
                    GameData.intVal(o, "str"), GameData.intVal(o, "dex"),
                    GameData.intVal(o, "int"), GameData.intVal(o, "con"),
                    GameData.intVal(o, "hpBase"), GameData.intVal(o, "hpPerLevel"),
                    GameData.intVal(o, "mpBase"), GameData.intVal(o, "mpPerLevel"),
                    GameData.str(o, "weapon"), GameData.str(o, "armor"),
                    spells, isCaster,
                    levelUp, prefersRanged,
                    GameData.doubleOr(o, "moveSpeed", 1.0), GameData.doubleOr(o, "spellSpeed", 1.0),
                    GameData.str(o, "description"));
            BY_ID.put(id, cc);
            ORDER.add(cc);
        }
        if (ORDER.isEmpty()) {
            throw new IllegalStateException("No classes defined in classes.json");
        }
    }

    public static CharClass get(String id) {
        CharClass cc = BY_ID.get(id);
        if (cc == null) throw new IllegalArgumentException("Unknown class id: " + id);
        return cc;
    }

    /** All classes, in definition order (as shown on the selection screen). */
    public static List<CharClass> all() {
        return List.copyOf(ORDER);
    }

    public static int count() {
        return ORDER.size();
    }

    /**
     * A <em>dedicated</em> caster (the JSON {@code isCaster} flag). This is an
     * identity flag (drives the selection-screen marker, INT-scaled mana, the
     * starting mana potion), <em>not</em> "can cast at all": any class with a
     * mana pool can cast a spell it has learned from a tome.
     */
    public boolean isSpellcaster() {
        return isCaster;
    }
}
