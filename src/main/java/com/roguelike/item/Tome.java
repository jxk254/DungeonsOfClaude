package com.roguelike.item;

import java.awt.Color;

/** A tome that teaches a spell when studied (read from the inventory). */
public class Tome extends Item {

    private final String spellId;

    public Tome(String id, String name, char glyph, Color color, String description, int value,
                int minDepth, String spellId) {
        super(id, name, glyph, color, description, value, minDepth);
        this.spellId = spellId;
    }

    public String getSpellId() { return spellId; }
}
