package com.roguelike.map;

import com.roguelike.entity.Monster;
import com.roguelike.item.Item;
import com.roguelike.util.FOV;
import com.roguelike.util.Point;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One dungeon floor: tiles, monsters, items on the ground and stairs. */
public class Level implements FOV.OpacityMap {

    public final int width;
    public final int height;
    public final int depth;
    public final LevelTheme theme;

    private final TileType[][] tiles;
    private final boolean[][] explored;
    private final boolean[][] visible;
    // Items lying on the floor, keyed by tile (y*width+x). A tile may hold several
    // (e.g. after a player drops onto an occupied spot), top-most last in the list.
    private final Map<Integer, List<Item>> groundItems = new HashMap<>();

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
    /** All items on a tile, top-most last; an empty (immutable) list if none. */
    public List<Item> itemsAt(int x, int y) {
        if (!inBounds(x, y)) return List.of();
        List<Item> stack = groundItems.get(y * width + x);
        return stack == null ? List.of() : stack;
    }

    /** The top-most item on a tile (what the map glyph shows), or null if empty. */
    public Item itemAt(int x, int y) {
        List<Item> stack = itemsAt(x, y);
        return stack.isEmpty() ? null : stack.get(stack.size() - 1);
    }

    public void addItem(int x, int y, Item item) {
        if (inBounds(x, y)) groundItems.computeIfAbsent(y * width + x, k -> new ArrayList<>()).add(item);
    }

    public void removeItem(int x, int y, Item item) {
        int k = y * width + x;
        List<Item> stack = groundItems.get(k);
        if (stack != null) {
            stack.remove(item);
            if (stack.isEmpty()) groundItems.remove(k);
        }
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
