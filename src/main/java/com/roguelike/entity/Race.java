package com.roguelike.entity;

import com.roguelike.util.GameData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A playable race, adjusting the hero's base attributes.
 *
 * <p>Definitions are loaded at runtime from {@code data/races.json} (see
 * {@link GameData}), so new races can be added or tweaked without recompiling.
 * The load order in the file is the order shown on the race-select screen.
 */
public final class Race {

    private static final Map<String, Race> BY_ID = new LinkedHashMap<>();
    private static final List<Race> ORDER = new ArrayList<>();

    public final String id;
    public final String displayName;
    public final int strMod;
    public final int dexMod;
    public final int intMod;
    public final int conMod;
    /** Racial movement-time multiplier (~1.0); higher = slower (e.g. dwarves), lower = faster (elves). */
    public final double moveSpeed;
    public final String description;

    private Race(String id, String displayName, int strMod, int dexMod, int intMod, int conMod,
                 double moveSpeed, String description) {
        this.id = id;
        this.displayName = displayName;
        this.strMod = strMod;
        this.dexMod = dexMod;
        this.intMod = intMod;
        this.conMod = conMod;
        this.moveSpeed = moveSpeed;
        this.description = description;
    }

    static {
        for (Map<String, Object> o : GameData.load("races")) {
            String id = GameData.str(o, "id");
            Race race = new Race(
                    id, GameData.str(o, "name"),
                    GameData.intVal(o, "str"), GameData.intVal(o, "dex"),
                    GameData.intVal(o, "int"), GameData.intVal(o, "con"),
                    GameData.doubleOr(o, "moveSpeed", 1.0),
                    GameData.str(o, "description"));
            BY_ID.put(id, race);
            ORDER.add(race);
        }
        if (ORDER.isEmpty()) {
            throw new IllegalStateException("No races defined in races.json");
        }
    }

    public static Race get(String id) {
        Race r = BY_ID.get(id);
        if (r == null) throw new IllegalArgumentException("Unknown race id: " + id);
        return r;
    }

    /** All races, in definition order (as shown on the selection screen). */
    public static List<Race> all() {
        return List.copyOf(ORDER);
    }

    public static int count() {
        return ORDER.size();
    }
}
