package com.roguelike.item;

import java.awt.Color;

/** Potions and scrolls that are used up when applied. */
public class Consumable extends Item {

    public enum Effect {
        HEAL, RESTORE_MANA, FULL_HEAL, CURE_POISON, TELEPORT,
        STRENGTH, DEXTERITY, INTELLECT, MAX_HP, MAX_MP, EXPERIENCE,
        MAGIC_MAP, LIGHTNING_SCROLL, FIREBALL_SCROLL, FEAR, TORMENT
    }

    private final Effect effect;
    private final int magnitude;

    public Consumable(String id, String name, char glyph, Color color, String description, int value,
                      int minDepth, Effect effect, int magnitude) {
        super(id, name, glyph, color, description, value, minDepth);
        this.effect = effect;
        this.magnitude = magnitude;
    }

    public Effect getEffect() { return effect; }
    public int getMagnitude() { return magnitude; }
}
