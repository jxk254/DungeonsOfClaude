package com.roguelike.item;

import com.roguelike.magic.Spell;
import com.roguelike.magic.SpellBook;
import com.roguelike.util.GameData;

import java.awt.Color;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Central catalogue of every concrete item, addressable by string id.
 *
 * <p>Definitions are loaded at runtime from the JSON data files
 * ({@code data/weapons.json}, {@code armor.json}, {@code trinkets.json},
 * {@code consumables.json}) via {@link GameData}, so the roster can be modded
 * without touching code. Spell tomes are generated from {@link SpellBook}, which
 * is itself loaded from {@code data/spells.json}.
 *
 * <p>Every item carries a {@code minDepth} (1-10): the shallowest floor on which
 * it can be generated as loot, so more powerful gear only turns up deeper down.
 */
public final class ItemRegistry {

    private static final Map<String, Item> ITEMS = new LinkedHashMap<>();

    static {
        loadWeapons();
        loadArmor();
        loadTrinkets();
        loadConsumables();
        loadTomes();
    }

    private static void loadWeapons() {
        for (Map<String, Object> o : GameData.load("weapons")) {
            weapon(GameData.str(o, "id"), GameData.str(o, "name"), color(o),
                    GameData.intVal(o, "dice"), GameData.intVal(o, "sides"), GameData.intVal(o, "bonus"),
                    DamageType.valueOf(GameData.str(o, "damageType")),
                    GameData.boolVal(o, "ranged"), GameData.boolVal(o, "twoHanded"),
                    GameData.intVal(o, "value"), GameData.intVal(o, "minDepth"),
                    GameData.doubleOr(o, "speed", 1.0));
        }
    }

    private static void loadArmor() {
        for (Map<String, Object> o : GameData.load("armor")) {
            armor(GameData.str(o, "id"), GameData.str(o, "name"), color(o),
                    GameData.intVal(o, "defense"), Armor.Slot.valueOf(GameData.str(o, "slot")),
                    GameData.intVal(o, "value"), GameData.intVal(o, "minDepth"));
        }
    }

    private static void loadTrinkets() {
        for (Map<String, Object> o : GameData.load("trinkets")) {
            trinket(GameData.str(o, "id"), GameData.str(o, "name"), color(o),
                    Trinket.Slot.valueOf(GameData.str(o, "slot")),
                    GameData.intVal(o, "str"), GameData.intVal(o, "dex"), GameData.intVal(o, "int"),
                    GameData.intVal(o, "con"), GameData.intVal(o, "atk"), GameData.intVal(o, "def"),
                    GameData.intVal(o, "value"), GameData.intVal(o, "minDepth"));
        }
    }

    private static void loadConsumables() {
        for (Map<String, Object> o : GameData.load("consumables")) {
            consumable(GameData.str(o, "id"), GameData.str(o, "name"), color(o),
                    Consumable.Effect.valueOf(GameData.str(o, "effect")),
                    GameData.intVal(o, "magnitude"), GameData.intVal(o, "value"), GameData.intVal(o, "minDepth"));
        }
    }

    private static void loadTomes() {
        // One tome per spell, gated to the spell's own minDepth. Spells (and thus
        // tomes) come from data/spells.json via SpellBook.
        Color arcane = new Color(0xC08CFF);
        for (Spell sp : SpellBook.all()) {
            String id = "tome_" + sp.id;
            ITEMS.put(id, new Tome(id, "Tome of " + sp.name, '+', arcane,
                    "Tome of " + sp.name, sp.mpCost * 8 + 30, sp.minDepth, sp.id));
        }
    }

    private ItemRegistry() {}

    /** Parse an item's "color" field ("#RRGGBB") into a {@link Color}. */
    private static Color color(Map<String, Object> o) {
        return Color.decode(GameData.str(o, "color"));
    }

    private static void weapon(String id, String name, Color color, int dc, int ds, int bonus,
                               DamageType type, boolean ranged, boolean twoHanded, int value, int minDepth,
                               double speed) {
        char glyph = ranged ? '}' : (twoHanded ? '/' : ')');
        ITEMS.put(id, new Weapon(id, name, glyph, color, name, value, minDepth, dc, ds, bonus, type, ranged, twoHanded, speed));
    }

    private static void armor(String id, String name, Color color, int def, Armor.Slot slot,
                              int value, int minDepth) {
        char glyph = slot == Armor.Slot.SHIELD ? '0' : '[';
        ITEMS.put(id, new Armor(id, name, glyph, color, name, value, minDepth, def, slot));
    }

    private static void trinket(String id, String name, Color color, Trinket.Slot slot,
                                int str, int dex, int intl, int con, int atk, int def,
                                int value, int minDepth) {
        char glyph = slot == Trinket.Slot.RING ? '=' : '"';
        ITEMS.put(id, new Trinket(id, name, glyph, color, name, value, minDepth, slot, str, dex, intl, con, atk, def));
    }

    private static void consumable(String id, String name, Color color, Consumable.Effect effect,
                                   int magnitude, int value, int minDepth) {
        char glyph = Consumable.isScrollEffect(effect) ? '?' : '!';
        ITEMS.put(id, new Consumable(id, name, glyph, color, name, value, minDepth, effect, magnitude));
    }

    public static Item get(String id) {
        Item item = ITEMS.get(id);
        if (item == null) throw new IllegalArgumentException("Unknown item id: " + id);
        return item;
    }

    public static Weapon weapon(String id) { return (Weapon) get(id); }
    public static Armor armor(String id) { return (Armor) get(id); }

    // ---- category listings (optionally gated to items available by a depth) ----
    public static List<String> weaponIds() { return idsOfType(Weapon.class, Integer.MAX_VALUE); }
    public static List<String> armorIds() { return idsOfType(Armor.class, Integer.MAX_VALUE); }
    public static List<String> trinketIds() { return idsOfType(Trinket.class, Integer.MAX_VALUE); }
    public static List<String> consumableIds() { return idsOfType(Consumable.class, Integer.MAX_VALUE); }

    public static List<String> tomeIds() { return idsOfType(Tome.class, Integer.MAX_VALUE); }

    public static List<String> weaponIds(int depth) { return idsOfType(Weapon.class, depth); }
    public static List<String> armorIds(int depth) { return idsOfType(Armor.class, depth); }
    public static List<String> trinketIds(int depth) { return idsOfType(Trinket.class, depth); }
    public static List<String> consumableIds(int depth) { return idsOfType(Consumable.class, depth); }
    public static List<String> tomeIds(int depth) { return idsOfType(Tome.class, depth); }

    /** Total number of distinct item templates in the game. */
    public static int count() { return ITEMS.size(); }

    private static List<String> idsOfType(Class<?> type, int maxDepth) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Item> e : ITEMS.entrySet()) {
            if (type.isInstance(e.getValue()) && e.getValue().getMinDepth() <= maxDepth) {
                out.add(e.getKey());
            }
        }
        return out;
    }
}
