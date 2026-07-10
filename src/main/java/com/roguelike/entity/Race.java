package com.roguelike.entity;

/** The five playable races, each adjusting the base attributes. */
public enum Race {
    HUMAN("Human", 1, 1, 1, 1, "Adaptable and versatile; no weaknesses."),
    ELF("Elf", -1, 2, 3, -1, "Graceful and keen of mind, but frail."),
    DWARF("Dwarf", 2, -2, 0, 3, "Stout and hardy, slow but tough as stone."),
    ORC("Orc", 4, -1, -2, 2, "Brutally strong, but dim and clumsy."),
    HALFLING("Halfling", -2, 3, 1, 0, "Small, nimble and lucky.");

    public final String displayName;
    public final int strMod;
    public final int dexMod;
    public final int intMod;
    public final int conMod;
    public final String description;

    Race(String displayName, int strMod, int dexMod, int intMod, int conMod, String description) {
        this.displayName = displayName;
        this.strMod = strMod;
        this.dexMod = dexMod;
        this.intMod = intMod;
        this.conMod = conMod;
        this.description = description;
    }
}
