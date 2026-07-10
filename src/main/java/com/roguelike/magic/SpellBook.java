package com.roguelike.magic;

import com.roguelike.item.DamageType;
import com.roguelike.util.GameData;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Registry of every spell. Beyond the class-granted starters, spells can be
 * learned by studying tomes found in the dungeon. Each spell records the
 * shallowest floor a tome of it appears on ({@code minDepth}) and the
 * intelligence required to study it ({@code minInt}) — so the mightiest magic
 * turns up deep down but only the keenest minds can wield it.
 *
 * <p>Definitions are loaded at runtime from {@code data/spells.json} (see
 * {@link GameData}), so the spell list can be modded without touching code.
 * Spell list is inspired by Dungeons &amp; Dragons.
 */
public final class SpellBook {

    private static final Map<String, Spell> SPELLS = new LinkedHashMap<>();

    static {
        for (Map<String, Object> o : GameData.load("spells")) {
            add(new Spell(
                    GameData.str(o, "id"), GameData.str(o, "name"), GameData.intVal(o, "mp"),
                    Spell.Kind.valueOf(GameData.str(o, "kind")),
                    GameData.intVal(o, "dice"), GameData.intVal(o, "sides"), GameData.intVal(o, "bonus"),
                    DamageType.valueOf(GameData.str(o, "damageType")),
                    GameData.intVal(o, "range"), GameData.intVal(o, "radius"), GameData.intVal(o, "statusTurns"),
                    GameData.intVal(o, "minDepth"), GameData.intVal(o, "minInt")));
        }
    }

    private SpellBook() {}

    private static void add(Spell s) {
        SPELLS.put(s.id, s);
    }

    public static Spell get(String id) {
        Spell s = SPELLS.get(id);
        if (s == null) throw new IllegalArgumentException("Unknown spell id: " + id);
        return s;
    }

    public static Collection<Spell> all() {
        return SPELLS.values();
    }
}
