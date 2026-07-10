package com.roguelike.entity;

/** The four core attributes shared by all creatures. */
public final class Stats {
    public int strength;
    public int dexterity;
    public int intelligence;
    public int constitution;

    public Stats(int strength, int dexterity, int intelligence, int constitution) {
        this.strength = strength;
        this.dexterity = dexterity;
        this.intelligence = intelligence;
        this.constitution = constitution;
    }

    public Stats copy() {
        return new Stats(strength, dexterity, intelligence, constitution);
    }
}
