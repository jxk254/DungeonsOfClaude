package com.roguelike.entity;

/**
 * The fifteen playable classes. Each defines attribute bonuses, hit/mana
 * progression, starting equipment and a starting spell list (spell ids that
 * resolve against {@link com.roguelike.magic.SpellBook}).
 */
public enum CharClass {
    WARRIOR("Warrior", 3, 1, 0, 2, 12, 6, 0, 0,
            "longsword", "chain", new String[]{},
            "A master of arms. Tremendous durability, no magic."),
    KNIGHT("Knight", 2, 0, 0, 3, 13, 6, 0, 0,
            "longsword", "plate", new String[]{},
            "An armoured champion. The toughest body in the dungeon."),
    BARBARIAN("Barbarian", 4, 1, -1, 3, 14, 7, 0, 0,
            "battleaxe", "leather", new String[]{},
            "A savage berserker. Enormous health and crushing blows."),
    PALADIN("Paladin", 3, 0, 1, 2, 11, 5, 4, 2,
            "mace", "chain", new String[]{"heal", "smite"},
            "A holy warrior blending steel and divine light."),
    RANGER("Ranger", 1, 2, 1, 1, 9, 4, 3, 2,
            "bow", "leather", new String[]{"frostbite"},
            "A hunter of the wilds, deadly at range."),
    ROGUE("Rogue", 1, 4, 0, 1, 8, 4, 0, 0,
            "dagger", "leather", new String[]{},
            "A nimble cutthroat who strikes hard from the shadows."),
    ASSASSIN("Assassin", 1, 4, 1, 0, 8, 4, 3, 1,
            "dagger", "leather", new String[]{"poisoncloud"},
            "A silent killer wielding blade and venom."),
    MONK("Monk", 2, 3, 1, 2, 10, 4, 3, 2,
            "staff", "robe", new String[]{"heal"},
            "A disciplined martial artist. Fast, tough, unarmoured."),
    BARD("Bard", 1, 3, 2, 1, 8, 4, 4, 3,
            "rapier", "leather", new String[]{"confusion", "heal"},
            "A charming trickster mixing song, steel and spell."),
    MAGE("Mage", 0, 1, 4, 1, 6, 3, 10, 8,
            "staff", "robe", new String[]{"firebolt", "magicmissile", "frostbite"},
            "A scholar of the arcane. Devastating spells, frail body."),
    SORCERER("Sorcerer", 0, 1, 4, 1, 6, 4, 12, 9,
            "wand", "robe", new String[]{"fireball", "lightning"},
            "A born wielder of raw elemental power."),
    WARLOCK("Warlock", 1, 0, 4, 2, 7, 4, 9, 7,
            "staff", "robe", new String[]{"drainlife", "poisoncloud"},
            "A pact-bound caster who feeds on the life of foes."),
    NECROMANCER("Necromancer", 0, 0, 4, 2, 6, 4, 11, 9,
            "staff", "robe", new String[]{"drainlife", "icestorm"},
            "A master of death magic and decay."),
    DRUID("Druid", 1, 2, 3, 2, 8, 4, 6, 4,
            "staff", "leather", new String[]{"frostbite", "heal"},
            "A guardian of nature commanding frost and growth."),
    CLERIC("Cleric", 2, 0, 3, 2, 9, 5, 6, 4,
            "mace", "chain", new String[]{"heal", "greaterheal", "smite"},
            "A devout healer and banisher of the undead.");

    public final String displayName;
    public final int strBonus;
    public final int dexBonus;
    public final int intBonus;
    public final int conBonus;
    public final int hpBase;
    public final int hpPerLevel;
    public final int mpBase;
    public final int mpPerLevel;
    public final String startingWeapon;
    public final String startingArmor;
    public final String[] startingSpells;
    public final String description;

    CharClass(String displayName, int strBonus, int dexBonus, int intBonus, int conBonus,
              int hpBase, int hpPerLevel, int mpBase, int mpPerLevel,
              String startingWeapon, String startingArmor, String[] startingSpells,
              String description) {
        this.displayName = displayName;
        this.strBonus = strBonus;
        this.dexBonus = dexBonus;
        this.intBonus = intBonus;
        this.conBonus = conBonus;
        this.hpBase = hpBase;
        this.hpPerLevel = hpPerLevel;
        this.mpBase = mpBase;
        this.mpPerLevel = mpPerLevel;
        this.startingWeapon = startingWeapon;
        this.startingArmor = startingArmor;
        this.startingSpells = startingSpells;
        this.description = description;
    }

    public boolean isSpellcaster() {
        return mpBase > 0;
    }
}
