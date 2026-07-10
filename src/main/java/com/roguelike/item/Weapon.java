package com.roguelike.item;

import com.roguelike.util.RNG;

import java.awt.Color;

/** A wieldable weapon with dice-based damage. */
public class Weapon extends Item {
    private final int diceCount;
    private final int diceSides;
    private final int bonus;
    private final DamageType damageType;
    private final boolean ranged;
    private final boolean twoHanded;
    /** Time an attack with this weapon costs, in action-economy units (~1.0). */
    private final double speed;

    public Weapon(String id, String name, char glyph, Color color, String description, int value,
                  int minDepth, int diceCount, int diceSides, int bonus, DamageType damageType,
                  boolean ranged, boolean twoHanded, double speed) {
        super(id, name, glyph, color, description, value, minDepth);
        this.diceCount = diceCount;
        this.diceSides = diceSides;
        this.bonus = bonus;
        this.damageType = damageType;
        this.ranged = ranged;
        this.twoHanded = twoHanded;
        this.speed = speed;
    }

    public int rollDamage() {
        return RNG.roll(diceCount, diceSides) + bonus;
    }

    public int averageDamage() {
        return (diceCount * (diceSides + 1)) / 2 + bonus;
    }

    public int getDiceCount() { return diceCount; }
    public int getDiceSides() { return diceSides; }
    public int getBonus() { return bonus; }
    public DamageType getDamageType() { return damageType; }
    public boolean isRanged() { return ranged; }
    public boolean isTwoHanded() { return twoHanded; }
    public double getSpeed() { return speed; }

    /** Attack reach in tiles: 1 for melee, longer for ranged weapons. */
    public int range() {
        if (!ranged) return 1;
        return twoHanded ? 8 : 6; // bows/crossbows reach further than thrown/slings
    }

    public String damageString() {
        String d = diceCount + "d" + diceSides + (bonus != 0 ? (bonus > 0 ? "+" + bonus : String.valueOf(bonus)) : "");
        return d + " " + damageType.label;
    }
}
