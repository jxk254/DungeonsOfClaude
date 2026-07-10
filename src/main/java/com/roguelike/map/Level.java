package com.roguelike.map;

import com.roguelike.entity.Monster;
import com.roguelike.item.Item;
import com.roguelike.util.FOV;
import com.roguelike.util.Point;

import java.util.ArrayList;
import java.util.List;

/** One dungeon floor: tiles, monsters, items on the ground and stairs. */
public class Level implements FOV.OpacityMap {

    public final int width;
    public final int height;
    public final int depth;
    public final LevelTheme theme;

    private final TileType[][] tiles;
    private final boolean[][] explored;
    private final boolean[][] visible;
    private final Item[][] groundItems;

    private final List<Monster> monsters = new ArrayList<>();

    private Point stairsDown;
    private Point stairsUp;
    private Point entrance;

    public Level(int width, int height, int depth) {
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.theme = LevelTheme.forDepth(depth);
        this.tiles = new TileType[height][width];
        this.explored = new boolean[height][width];
        this.visible = new boolean[height][width];
        this.groundItems = new Item[height][width];
        for (TileType[] row : tiles) {
            java.util.Arrays.fill(row, TileType.WALL);
        }
    }

    // ---- tiles ----------------------------------------------------------
    public TileType tileAt(int x, int y) {
        return inBounds(x, y) ? tiles[y][x] : TileType.WALL;
    }

    public void setTile(int x, int y, TileType type) {
        if (inBounds(x, y)) tiles[y][x] = type;
    }

    @Override
    public boolean inBounds(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height;
    }

    @Override
    public boolean isOpaque(int x, int y) {
        return tileAt(x, y).opaque;
    }

    public boolean isWalkable(int x, int y) {
        return tileAt(x, y).walkable;
    }

    /** Walkable and not occupied by a living monster. */
    public boolean isPassable(int x, int y) {
        return isWalkable(x, y) && monsterAt(x, y) == null;
    }

    // ---- visibility -----------------------------------------------------
    public boolean isExplored(int x, int y) { return inBounds(x, y) && explored[y][x]; }
    public boolean isVisible(int x, int y) { return inBounds(x, y) && visible[y][x]; }

    public void computeFov(int px, int py, int radius) {
        for (boolean[] row : visible) java.util.Arrays.fill(row, false);
        FOV.compute(this, px, py, radius, (x, y) -> {
            if (inBounds(x, y)) {
                visible[y][x] = true;
                explored[y][x] = true;
            }
        });
    }

    public void revealAll() {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                explored[y][x] = true;
            }
        }
    }

    // ---- monsters -------------------------------------------------------
    public List<Monster> monsters() { return monsters; }

    public void addMonster(Monster m) { monsters.add(m); }

    public Monster monsterAt(int x, int y) {
        for (Monster m : monsters) {
            if (m.isAlive() && m.getX() == x && m.getY() == y) return m;
        }
        return null;
    }

    public void removeDead() {
        monsters.removeIf(m -> !m.isAlive());
    }

    // ---- ground items ---------------------------------------------------
    public Item itemAt(int x, int y) {
        return inBounds(x, y) ? groundItems[y][x] : null;
    }

    public void setItem(int x, int y, Item item) {
        if (inBounds(x, y)) groundItems[y][x] = item;
    }

    public void removeItem(int x, int y) {
        if (inBounds(x, y)) groundItems[y][x] = null;
    }

    // ---- stairs / entrance ---------------------------------------------
    public Point getStairsDown() { return stairsDown; }
    public void setStairsDown(Point p) { stairsDown = p; }
    public Point getStairsUp() { return stairsUp; }
    public void setStairsUp(Point p) { stairsUp = p; }
    public Point getEntrance() { return entrance; }
    public void setEntrance(Point p) { entrance = p; }

    public boolean isFinalDepth() {
        return depth >= LevelTheme.maxDepth();
    }
}
