package com.roguelike.item;

/** Elemental / physical damage classifications used by weapons and spells. */
public enum DamageType {
    PHYSICAL("physical"),
    FIRE("fire"),
    ICE("ice"),
    LIGHTNING("lightning"),
    POISON("poison"),
    HOLY("holy"),
    DARK("dark");

    public final String label;

    DamageType(String label) {
        this.label = label;
    }
}
