package com.roguelike.entity;

import com.roguelike.item.DamageType;
import com.roguelike.util.GameData;

import java.awt.Color;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Immutable template describing a kind of monster. Concrete {@link Monster}
 * instances are spawned from these.
 *
 * <p>Definitions are loaded at runtime from {@code data/monsters.json} (see
 * {@link GameData}), so the bestiary can be modded without touching code. Each
 * monster carries a {@code minDepth} (1-10): the shallowest floor it may be
 * spawned on, so dangerous monsters cannot appear too early.
 */
public final class MonsterType {

    /** Special behaviours layered on top of basic melee. */
    public enum Trait {
        NONE,      // ordinary melee attacker
        RANGED,    // can attack from a distance
        POISON,    // inflicts poison on hit
        CONFUSE,   // can confuse the victim on hit
        REGEN,     // regenerates health each turn
        FIRE       // deals fire damage on hit
    }

    private static final Map<String, MonsterType> TYPES = new LinkedHashMap<>();

    public final String id;
    public final String name;
    public final char glyph;
    public final Color color;
    public final int maxHp;
    public final int attack;
    public final int defense;
    public final int diceCount;
    public final int diceSides;
    public final int damageBonus;
    public final DamageType damageType;
    public final int xp;
    public final Trait trait;
    public final boolean boss;
    /** Shallowest floor this monster may spawn on (1-10). */
    public final int minDepth;
    /** Deepest floor this monster may spawn on (1-10); it fades out past this. */
    public final int maxDepth;
    /** Time a move costs, in action-economy units (~1.0). */
    public final double moveSpeed;
    /** Time an attack costs, in action-economy units (~1.0). */
    public final double attackSpeed;

    private MonsterType(String id, String name, char glyph, Color color, int maxHp, int attack,
                        int defense, int diceCount, int diceSides, int damageBonus,
                        DamageType damageType, int xp, Trait trait, boolean boss, int minDepth, int maxDepth,
                        double moveSpeed, double attackSpeed) {
        this.id = id;
        this.name = name;
        this.glyph = glyph;
        this.color = color;
        this.maxHp = maxHp;
        this.attack = attack;
        this.defense = defense;
        this.diceCount = diceCount;
        this.diceSides = diceSides;
        this.damageBonus = damageBonus;
        this.damageType = damageType;
        this.xp = xp;
        this.trait = trait;
        this.boss = boss;
        this.minDepth = minDepth;
        this.maxDepth = maxDepth;
        this.moveSpeed = moveSpeed;
        this.attackSpeed = attackSpeed;
    }

    static {
        for (Map<String, Object> o : GameData.load("monsters")) {
            String id = GameData.str(o, "id");
            String glyph = GameData.str(o, "glyph");
            TYPES.put(id, new MonsterType(
                    id, GameData.str(o, "name"),
                    glyph.isEmpty() ? '?' : glyph.charAt(0),
                    Color.decode(GameData.str(o, "color")),
                    GameData.intVal(o, "hp"), GameData.intVal(o, "attack"), GameData.intVal(o, "defense"),
                    GameData.intVal(o, "dice"), GameData.intVal(o, "sides"), GameData.intVal(o, "bonus"),
                    DamageType.valueOf(GameData.str(o, "damageType")),
                    GameData.intVal(o, "xp"), Trait.valueOf(GameData.str(o, "trait")),
                    GameData.boolVal(o, "boss"), GameData.intVal(o, "minDepth"),
                    o.containsKey("maxDepth") ? GameData.intVal(o, "maxDepth") : 10,
                    GameData.doubleOr(o, "moveSpeed", 1.0), GameData.doubleOr(o, "attackSpeed", 1.0)));
        }
    }

    public static MonsterType get(String id) {
        MonsterType t = TYPES.get(id);
        if (t == null) throw new IllegalArgumentException("Unknown monster id: " + id);
        return t;
    }

    public static Collection<MonsterType> all() {
        return TYPES.values();
    }

    public static int count() {
        return TYPES.size();
    }
}
