package com.roguelike.item;

import java.awt.Color;

/** Base type for everything that can sit on the floor or in the inventory. */
public abstract class Item {
    protected final String id;
    protected final String name;
    protected final char glyph;
    protected final Color color;
    protected final String description;
    protected final int value;
    /** Shallowest dungeon depth (1-10) on which this item may be generated as loot. */
    protected final int minDepth;

    protected Item(String id, String name, char glyph, Color color, String description,
                   int value, int minDepth) {
        this.id = id;
        this.name = name;
        this.glyph = glyph;
        this.color = color;
        this.description = description;
        this.value = value;
        this.minDepth = minDepth;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public char getGlyph() { return glyph; }
    public Color getColor() { return color; }
    public String getDescription() { return description; }
    public int getValue() { return value; }
    public int getMinDepth() { return minDepth; }
}
