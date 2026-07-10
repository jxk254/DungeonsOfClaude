package com.roguelike.map;

/**
 * Semantic tile roles. Concrete glyphs and colours are supplied per level by
 * {@link LevelTheme}, so the same role looks different on each floor.
 */
public enum TileType {
    WALL(false, true),
    FLOOR(true, false),
    DECOR_FLOOR(true, false),   // cosmetic, walkable (grass, bones, rubble...)
    DECOR_BLOCK(false, true),   // cosmetic, blocking (pillar, tree, lava, spire...)
    STAIRS_DOWN(true, false),
    STAIRS_UP(true, false);

    public final boolean walkable;
    public final boolean opaque;

    TileType(boolean walkable, boolean opaque) {
        this.walkable = walkable;
        this.opaque = opaque;
    }
}
