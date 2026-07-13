package com.roguelike.entity;

import java.awt.Color;

/** Anything that occupies a tile, has health, and can be drawn. */
public abstract class Entity {
    protected String name;
    protected char glyph;
    protected Color color;

    protected int x;
    protected int y;

    protected int hp;
    protected int maxHp;

    // Temporary status effects (turns remaining).
    protected int poisonTurns;
    protected int confusionTurns;

    protected Entity(String name, char glyph, Color color, int maxHp) {
        this.name = name;
        this.glyph = glyph;
        this.color = color;
        this.maxHp = maxHp;
        this.hp = maxHp;
    }

    public String getName() { return name; }
    public char getGlyph() { return glyph; }
    public Color getColor() { return color; }

    public int getX() { return x; }
    public int getY() { return y; }
    public void setPosition(int x, int y) { this.x = x; this.y = y; }

    /** Chebyshev (8-directional) distance to another entity. */
    public int distanceTo(Entity other) {
        return Math.max(Math.abs(x - other.x), Math.abs(y - other.y));
    }

    public int getHp() { return hp; }
    public int getMaxHp() { return maxHp; }
    public boolean isAlive() { return hp > 0; }

    public void damage(int amount) {
        hp -= Math.max(0, amount);
        if (hp < 0) hp = 0;
    }

    public void heal(int amount) {
        hp = Math.min(getMaxHp(), hp + Math.max(0, amount));
    }

    public void applyPoison(int turns) { poisonTurns = Math.max(poisonTurns, turns); }
    public void curePoison() { poisonTurns = 0; }
    public void applyConfusion(int turns) { confusionTurns = Math.max(confusionTurns, turns); }
    public boolean isConfused() { return confusionTurns > 0; }
    public boolean isPoisoned() { return poisonTurns > 0; }

    /** Returns poison damage dealt this tick (0 if not poisoned). */
    public int tickStatuses() {
        int poisonDamage = 0;
        if (poisonTurns > 0) {
            poisonDamage = 1;
            damage(poisonDamage);
            poisonTurns--;
        }
        if (confusionTurns > 0) {
            confusionTurns--;
        }
        return poisonDamage;
    }

    /** Attack rating used by the combat system. */
    public abstract int attackPower();

    /** Defence rating used by the combat system. */
    public abstract int defensePower();

    /** Damage dice roll for a basic melee/ranged attack. */
    public abstract int rollDamage();
}
