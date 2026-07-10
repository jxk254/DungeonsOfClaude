package com.roguelike.map;

import java.awt.Color;

/**
 * The look-and-feel and monster roster for a single depth. There are ten,
 * one per dungeon level, so both scenery and mobs change as you descend.
 */
public final class LevelTheme {

    public final String name;
    public final char wallGlyph;
    public final Color wallColor;
    public final char floorGlyph;
    public final Color floorColor;

    public final char decorFloorGlyph;
    public final Color decorFloorColor;
    public final double decorFloorChance;

    public final char decorBlockGlyph;
    public final Color decorBlockColor;
    public final double decorBlockChance;

    public final Color stairsColor;
    public final String[] monsterIds;

    // Human-readable names/descriptions used by the "look" command.
    public final String wallDesc;
    public final String floorDesc;
    public final String decorFloorDesc;
    public final String decorBlockDesc;

    private LevelTheme(String name, char wallGlyph, Color wallColor, char floorGlyph, Color floorColor,
                       char decorFloorGlyph, Color decorFloorColor, double decorFloorChance,
                       char decorBlockGlyph, Color decorBlockColor, double decorBlockChance,
                       Color stairsColor, String[] monsterIds,
                       String wallDesc, String floorDesc, String decorFloorDesc, String decorBlockDesc) {
        this.name = name;
        this.wallGlyph = wallGlyph;
        this.wallColor = wallColor;
        this.floorGlyph = floorGlyph;
        this.floorColor = floorColor;
        this.decorFloorGlyph = decorFloorGlyph;
        this.decorFloorColor = decorFloorColor;
        this.decorFloorChance = decorFloorChance;
        this.decorBlockGlyph = decorBlockGlyph;
        this.decorBlockColor = decorBlockColor;
        this.decorBlockChance = decorBlockChance;
        this.stairsColor = stairsColor;
        this.monsterIds = monsterIds;
        this.wallDesc = wallDesc;
        this.floorDesc = floorDesc;
        this.decorFloorDesc = decorFloorDesc;
        this.decorBlockDesc = decorBlockDesc;
    }

    private static final LevelTheme[] THEMES = {
            // 1 — Dungeon
            new LevelTheme("the Dungeon",
                    '#', new Color(0x8A8F98), '.', new Color(0x55585E),
                    ',', new Color(0x6B5A3E), 0.06,
                    'O', new Color(0x9AA0A6), 0.02,
                    new Color(0xE8D24A),
                    new String[]{"rat", "giant_rat", "bat", "kobold", "goblin", "goblin_archer",
                            "cockroach", "sewer_snake", "giant_bat", "hobgoblin"},
                    "Mortared stone wall, damp and mossy.",
                    "A worn flagstone floor.",
                    "Scattered rubble and grit.",
                    "A squat stone pillar."),
            // 2 — Caves
            new LevelTheme("the Caves",
                    '#', new Color(0x7A5A38), '.', new Color(0x4A3A28),
                    '.', new Color(0x5A4A34), 0.05,
                    '^', new Color(0x9AA0A6), 0.05,
                    new Color(0xE8D24A),
                    new String[]{"bat", "giant_bat", "cave_spider", "giant_spider", "troglodyte",
                            "rockworm", "myconid", "deep_gnome", "cave_bear", "kobold"},
                    "Rough natural rock, cold to the touch.",
                    "Uneven cavern floor.",
                    "Loose gravel and pebbles.",
                    "A jagged stalagmite."),
            // 3 — Crypt
            new LevelTheme("the Crypt",
                    '#', new Color(0x6E7378), '.', new Color(0x44474C),
                    ',', new Color(0xC8C8C0), 0.05,
                    '+', new Color(0x8A8F98), 0.03,
                    new Color(0xB07CE0),
                    new String[]{"skeleton", "skeleton_archer", "zombie", "ghoul", "wight",
                            "wraith", "skeletal_knight", "lich_acolyte", "bat"},
                    "Carved crypt stone etched with epitaphs.",
                    "A dust-choked burial floor.",
                    "A litter of yellowed bones.",
                    "A sealed stone sarcophagus."),
            // 4 — Forest
            new LevelTheme("the Deep Forest",
                    '#', new Color(0x2F6B32), '.', new Color(0x3E7D3E),
                    '"', new Color(0x5BA85B), 0.14,
                    'T', new Color(0x2A5A2A), 0.06,
                    new Color(0xE8D24A),
                    new String[]{"wolf", "dire_wolf", "giant_bee", "boar", "bandit", "harpy",
                            "dryad", "treant", "giant_spider"},
                    "An impenetrable wall of thorny growth.",
                    "Soft mossy forest floor.",
                    "Tall swaying grass.",
                    "A towering ancient tree."),
            // 5 — Swamp
            new LevelTheme("the Sunken Swamp",
                    '#', new Color(0x3A4A2E), '.', new Color(0x4A5A34),
                    '~', new Color(0x4E7E6E), 0.12,
                    '&', new Color(0x5A7A3A), 0.05,
                    new Color(0xE8D24A),
                    new String[]{"green_slime", "giant_leech", "bullywug", "lizardman",
                            "bog_serpent", "will_o_wisp", "mud_golem", "giant_bee"},
                    "A muddy bank tangled with roots.",
                    "Boggy, sucking ground.",
                    "Shallow murky water.",
                    "A dense thicket of reeds."),
            // 6 — Ice Caverns
            new LevelTheme("the Ice Caverns",
                    '#', new Color(0x7FB8D8), '.', new Color(0xA6D4E8),
                    '*', new Color(0xFFFFFF), 0.08,
                    '^', new Color(0x8FD8FF), 0.05,
                    new Color(0xB07CE0),
                    new String[]{"ice_sprite", "frost_wolf", "ice_elemental", "yeti",
                            "white_wyrmling", "frost_giant", "bat"},
                    "A wall of solid glacial ice.",
                    "A treacherous sheet of frozen ground.",
                    "Glittering frost crystals.",
                    "A towering spire of ice."),
            // 7 — Volcanic
            new LevelTheme("the Molten Depths",
                    '#', new Color(0x6E2A22), '.', new Color(0x5A2A1E),
                    '.', new Color(0x8A3A1E), 0.05,
                    '~', new Color(0xFF6A2A), 0.07,
                    new Color(0xFFE24A),
                    new String[]{"fire_imp", "salamander", "hellhound", "fire_elemental",
                            "magma_golem", "fire_drake"},
                    "Cooled black obsidian, radiating heat.",
                    "Scorched, cracked bedrock.",
                    "Smouldering embers.",
                    "A pool of molten lava."),
            // 8 — Ruins
            new LevelTheme("the Ancient Ruins",
                    '#', new Color(0x8A8578), '.', new Color(0x565248),
                    ',', new Color(0x7A7568), 0.07,
                    'O', new Color(0x9A9588), 0.05,
                    new Color(0xE8D24A),
                    new String[]{"gargoyle", "animated_armor", "cultist", "specter",
                            "stone_golem", "harpy", "bandit"},
                    "Crumbling ancient masonry.",
                    "Cracked, root-split flagstones.",
                    "Broken debris and shattered tile.",
                    "A toppled marble column."),
            // 9 — The Abyss
            new LevelTheme("the Abyss",
                    '#', new Color(0x5A3A6E), '.', new Color(0x33223E),
                    '.', new Color(0x442E52), 0.05,
                    '^', new Color(0xE0503C), 0.05,
                    new Color(0xE0503C),
                    new String[]{"imp", "demon_hound", "succubus", "shadow_fiend",
                            "lesser_demon", "abyssal_knight"},
                    "A pulsing wall of dark, veined stone.",
                    "Cold obsidian etched with faint runes.",
                    "Faintly glowing infernal runes.",
                    "A cluster of jutting bone spikes."),
            // 10 — Dragon's Lair
            new LevelTheme("the Dragon's Lair",
                    '#', new Color(0x6E5A22), '.', new Color(0x4E2A1E),
                    '$', new Color(0xF2C64B), 0.08,
                    '^', new Color(0x8A6A2A), 0.04,
                    new Color(0xF2C64B),
                    new String[]{"dragonguard", "dragon_cultist", "drake", "wyvern", "young_dragon"},
                    "Soot-blackened stone, scored by talons.",
                    "A floor strewn with cinders and coin.",
                    "A glinting heap of scattered treasure.",
                    "A charred pile of gnawed bones.")
    };

    /** @param depth 1-based dungeon depth. */
    public static LevelTheme forDepth(int depth) {
        int index = Math.max(1, Math.min(THEMES.length, depth)) - 1;
        return THEMES[index];
    }

    public static int maxDepth() {
        return THEMES.length;
    }
}
