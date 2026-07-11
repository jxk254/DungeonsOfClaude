package com.roguelike.magic;

import com.roguelike.item.DamageType;
import com.roguelike.util.RNG;

/** A castable spell. Behaviour is driven by its {@link Kind}. */
public class Spell {

    public enum Kind {
        DAMAGE,   // ranged damage to a target (possibly area)
        HEAL,     // restores caster HP
        DRAIN,    // damages target, heals caster for half
        POISON,   // damages + poisons target(s)
        CONFUSE,  // confuses target(s)
        BUFF,     // self-buff: empowers the caster's melee strikes for a time
        DEFENSE   // self-ward: makes the caster invulnerable for a number of turns
    }

    public final String id;
    public final String name;
    public final int mpCost;
    public final Kind kind;
    public final int diceCount;
    public final int diceSides;
    public final int bonus;
    public final DamageType damageType;
    public final int range;       // 0 = self-targeted
    public final int radius;      // 0 = single tile, >0 = area of effect
    public final int statusTurns; // for POISON / CONFUSE
    public final int minDepth;    // shallowest floor a tome of this spell may drop on
    public final int minInt;      // intelligence required to study a tome of this spell

    public Spell(String id, String name, int mpCost, Kind kind, int diceCount, int diceSides,
                 int bonus, DamageType damageType, int range, int radius, int statusTurns,
                 int minDepth, int minInt) {
        this.id = id;
        this.name = name;
        this.mpCost = mpCost;
        this.kind = kind;
        this.diceCount = diceCount;
        this.diceSides = diceSides;
        this.bonus = bonus;
        this.damageType = damageType;
        this.range = range;
        this.radius = radius;
        this.statusTurns = statusTurns;
        this.minDepth = minDepth;
        this.minInt = minInt;
    }

    public int roll() {
        return RNG.roll(diceCount, diceSides) + bonus;
    }

    public boolean isTargeted() {
        return kind == Kind.DAMAGE || kind == Kind.DRAIN
                || kind == Kind.POISON || kind == Kind.CONFUSE;
    }

    public boolean isAreaEffect() {
        return radius > 0;
    }
}
