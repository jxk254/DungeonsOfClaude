package com.roguelike.map;

import com.roguelike.entity.Monster;
import com.roguelike.entity.MonsterType;
import com.roguelike.item.Consumable;
import com.roguelike.item.ItemRegistry;
import com.roguelike.util.Point;
import com.roguelike.util.RNG;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Procedural room-and-corridor generator. Produces a themed, populated level. */
public final class DungeonGenerator {

    private record Room(int x, int y, int w, int h) {
        int centerX() { return x + w / 2; }
        int centerY() { return y + h / 2; }
        boolean intersects(Room o) {
            return x <= o.x + o.w + 1 && x + w + 1 >= o.x
                    && y <= o.y + o.h + 1 && y + h + 1 >= o.y;
        }
        boolean containsInterior(int px, int py) {
            return px > x && px < x + w - 1 && py > y && py < y + h - 1;
        }
    }

    private DungeonGenerator() {}

    public static Level generate(int width, int height, int depth) {
        Level level = new Level(width, height, depth);
        List<Room> rooms = carveRooms(level, width, height);

        Room first = rooms.get(0);
        Point entrance = new Point(first.centerX(), first.centerY());
        level.setEntrance(entrance);
        level.setStairsUp(entrance);
        if (depth > 1) level.setTile(entrance.x(), entrance.y(), TileType.STAIRS_UP);

        decorate(level, rooms, entrance);

        List<Point> reachable = floodFill(level, entrance);

        // Stairs down (not on the final floor).
        if (depth < LevelTheme.maxDepth()) {
            Point down = farthestFrom(reachable, entrance);
            level.setTile(down.x(), down.y(), TileType.STAIRS_DOWN);
            level.setStairsDown(down);
        }

        populateMonsters(level, reachable, entrance, depth);
        placeItems(level, reachable, entrance, depth);

        return level;
    }

    // ---- room carving ---------------------------------------------------
    private static List<Room> carveRooms(Level level, int width, int height) {
        List<Room> rooms = new ArrayList<>();
        int attempts = 220;
        int maxRooms = 16;
        for (int i = 0; i < attempts && rooms.size() < maxRooms; i++) {
            int w = RNG.between(5, 11);
            int h = RNG.between(4, 8);
            int x = RNG.between(1, width - w - 2);
            int y = RNG.between(1, height - h - 2);
            Room room = new Room(x, y, w, h);
            boolean overlaps = false;
            for (Room other : rooms) {
                if (room.intersects(other)) { overlaps = true; break; }
            }
            if (overlaps) continue;
            carveRoom(level, room);
            if (!rooms.isEmpty()) {
                Room prev = rooms.get(rooms.size() - 1);
                carveCorridor(level, prev.centerX(), prev.centerY(), room.centerX(), room.centerY());
            }
            rooms.add(room);
        }
        return rooms;
    }

    private static void carveRoom(Level level, Room r) {
        for (int y = r.y(); y < r.y() + r.h(); y++) {
            for (int x = r.x(); x < r.x() + r.w(); x++) {
                level.setTile(x, y, TileType.FLOOR);
            }
        }
    }

    private static void carveCorridor(Level level, int x1, int y1, int x2, int y2) {
        if (RNG.chance(0.5)) {
            carveH(level, x1, x2, y1);
            carveV(level, y1, y2, x2);
        } else {
            carveV(level, y1, y2, x1);
            carveH(level, x1, x2, y2);
        }
    }

    private static void carveH(Level level, int x1, int x2, int y) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            level.setTile(x, y, TileType.FLOOR);
        }
    }

    private static void carveV(Level level, int y1, int y2, int x) {
        for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
            level.setTile(x, y, TileType.FLOOR);
        }
    }

    // ---- decoration -----------------------------------------------------
    private static void decorate(Level level, List<Room> rooms, Point entrance) {
        LevelTheme theme = level.theme;
        for (Room r : rooms) {
            for (int y = r.y(); y < r.y() + r.h(); y++) {
                for (int x = r.x(); x < r.x() + r.w(); x++) {
                    if (x == entrance.x() && y == entrance.y()) continue;
                    if (level.tileAt(x, y) != TileType.FLOOR) continue;
                    // Only decorate interior tiles so corridor mouths stay open.
                    boolean interior = r.containsInterior(x, y);
                    if (interior && RNG.chance(theme.decorBlockChance)) {
                        level.setTile(x, y, TileType.DECOR_BLOCK);
                    } else if (RNG.chance(theme.decorFloorChance)) {
                        level.setTile(x, y, TileType.DECOR_FLOOR);
                    }
                }
            }
        }
    }

    // ---- connectivity ---------------------------------------------------
    private static List<Point> floodFill(Level level, Point start) {
        boolean[][] seen = new boolean[level.height][level.width];
        List<Point> result = new ArrayList<>();
        Deque<Point> queue = new ArrayDeque<>();
        queue.add(start);
        seen[start.y()][start.x()] = true;
        int[] dx = {1, -1, 0, 0};
        int[] dy = {0, 0, 1, -1};
        while (!queue.isEmpty()) {
            Point p = queue.poll();
            result.add(p);
            for (int i = 0; i < 4; i++) {
                int nx = p.x() + dx[i];
                int ny = p.y() + dy[i];
                if (level.inBounds(nx, ny) && !seen[ny][nx] && level.isWalkable(nx, ny)) {
                    seen[ny][nx] = true;
                    queue.add(new Point(nx, ny));
                }
            }
        }
        return result;
    }

    private static Point farthestFrom(List<Point> points, Point origin) {
        Point best = origin;
        int bestDist = -1;
        for (Point p : points) {
            int d = Math.abs(p.x() - origin.x()) + Math.abs(p.y() - origin.y());
            if (d > bestDist) { bestDist = d; best = p; }
        }
        return best;
    }

    // ---- population -----------------------------------------------------
    private static void populateMonsters(Level level, List<Point> reachable, Point entrance, int depth) {
        if (depth == LevelTheme.maxDepth()) {
            // Final floor: the boss guards the far end plus an honour guard.
            Point bossSpot = farthestFrom(reachable, entrance);
            Monster boss = new Monster(MonsterType.get("ancient_dragon"));
            boss.setPosition(bossSpot.x(), bossSpot.y());
            level.addMonster(boss);
        }

        // Spawning is gated purely by each monster's depth band [minDepth, maxDepth]:
        // any non-boss monster whose band includes this floor may appear, so a
        // player meets neither something too dangerous nor a monster lingering far
        // past its zone. The level theme affects only the look, not who spawns.
        List<String> eligible = new ArrayList<>();
        for (MonsterType t : MonsterType.all()) {
            if (!t.boss && t.minDepth <= depth && depth <= t.maxDepth) eligible.add(t.id);
        }
        if (eligible.isEmpty()) return; // nothing in-band for this floor

        int count = 6 + depth * 2;
        int placed = 0, guard = 0;
        while (placed < count && guard < count * 40) {
            guard++;
            Point p = RNG.pick(reachable);
            if (isBlockedSpawn(level, p, entrance)) continue;
            String id = RNG.pick(eligible);
            Monster m = new Monster(MonsterType.get(id));
            m.setPosition(p.x(), p.y());
            level.addMonster(m);
            placed++;
        }
    }

    private static void placeItems(Level level, List<Point> reachable, Point entrance, int depth) {
        // Only items whose minimum depth has been reached may appear here.
        List<String> consumablePool = ItemRegistry.consumableIds(depth);
        int consumables = 3 + depth / 2;
        for (int i = 0; i < consumables; i++) {
            if (consumablePool.isEmpty()) break;
            String id = RNG.pick(consumablePool);
            // Healing and curing potions are over-abundant; thin them ~10%.
            if (isHealingOrCuringPotion(id) && RNG.chance(0.10)) continue;
            placeOne(level, reachable, entrance, id);
        }
        // One or two pieces of equipment, better on average as you descend.
        int gear = RNG.between(1, 2);
        for (int i = 0; i < gear; i++) {
            List<String> pool = RNG.chance(0.5) ? ItemRegistry.weaponIds(depth) : ItemRegistry.armorIds(depth);
            placeFromPool(level, reachable, entrance, pool);
        }
        // A chance at some jewellery (none is shallow enough on the first floors).
        if (RNG.oneIn(3)) {
            placeFromPool(level, reachable, entrance, ItemRegistry.trinketIds(depth));
        }
        // A chance at a spell tome to learn from.
        if (RNG.oneIn(3)) {
            placeFromPool(level, reachable, entrance, ItemRegistry.tomeIds(depth));
        }
    }

    /** Potions of healing (incl. full heal) and antidotes — the abundant staples. */
    private static boolean isHealingOrCuringPotion(String id) {
        if (ItemRegistry.get(id) instanceof Consumable c) {
            return switch (c.getEffect()) {
                case HEAL, FULL_HEAL, CURE_POISON -> true;
                default -> false;
            };
        }
        return false;
    }

    private static void placeFromPool(Level level, List<Point> reachable, Point entrance, List<String> pool) {
        if (pool.isEmpty()) return;
        placeOne(level, reachable, entrance, RNG.pick(pool));
    }

    private static void placeOne(Level level, List<Point> reachable, Point entrance, String itemId) {
        for (int tries = 0; tries < 60; tries++) {
            Point p = RNG.pick(reachable);
            if (isBlockedSpawn(level, p, entrance)) continue;
            if (!level.itemsAt(p.x(), p.y()).isEmpty()) continue; // one item per tile at generation
            level.addItem(p.x(), p.y(), ItemRegistry.get(itemId));
            return;
        }
    }

    private static boolean isBlockedSpawn(Level level, Point p, Point entrance) {
        if (p.distanceTo(entrance) < 5) return true;             // breathing room at the start
        if (level.monsterAt(p.x(), p.y()) != null) return true;
        TileType t = level.tileAt(p.x(), p.y());
        return t == TileType.STAIRS_DOWN || t == TileType.STAIRS_UP;
    }
}
