package com.roguelike.item;

import java.awt.Color;

/** Body armour or a shield. Both contribute to defence. */
public class Armor extends Item {

    public enum Slot { BODY, SHIELD, HELMET, GLOVES, BOOTS, CLOAK }

    private final int defense;
    private final Slot slot;

    public Armor(String id, String name, char glyph, Color color, String description, int value,
                 int minDepth, int defense, Slot slot) {
        super(id, name, glyph, color, description, value, minDepth);
        this.defense = defense;
        this.slot = slot;
    }

    public int getDefense() { return defense; }
    public Slot getSlot() { return slot; }
}
