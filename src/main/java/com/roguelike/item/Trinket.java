package com.roguelike.item;

import java.awt.Color;

/** Jewellery — rings and amulets — granting passive attribute or combat bonuses. */
public class Trinket extends Item {

    public enum Slot { AMULET, RING }

    private final Slot slot;
    private final int strBonus;
    private final int dexBonus;
    private final int intBonus;
    private final int conBonus;
    private final int attackBonus;
    private final int defenseBonus;

    public Trinket(String id, String name, char glyph, Color color, String description, int value,
                   int minDepth, Slot slot, int strBonus, int dexBonus, int intBonus, int conBonus,
                   int attackBonus, int defenseBonus) {
        super(id, name, glyph, color, description, value, minDepth);
        this.slot = slot;
        this.strBonus = strBonus;
        this.dexBonus = dexBonus;
        this.intBonus = intBonus;
        this.conBonus = conBonus;
        this.attackBonus = attackBonus;
        this.defenseBonus = defenseBonus;
    }

    public Slot getSlot() { return slot; }
    public int getStrBonus() { return strBonus; }
    public int getDexBonus() { return dexBonus; }
    public int getIntBonus() { return intBonus; }
    public int getConBonus() { return conBonus; }
    public int getAttackBonus() { return attackBonus; }
    public int getDefenseBonus() { return defenseBonus; }

    /** Human-readable bonus summary, e.g. "+2 STR, +1 defence". */
    public String bonusString() {
        StringBuilder sb = new StringBuilder();
        appendBonus(sb, strBonus, "STR");
        appendBonus(sb, dexBonus, "DEX");
        appendBonus(sb, intBonus, "INT");
        appendBonus(sb, conBonus, "CON");
        appendBonus(sb, attackBonus, "attack");
        appendBonus(sb, defenseBonus, "defence");
        return sb.length() == 0 ? "no bonus" : sb.toString();
    }

    private static void appendBonus(StringBuilder sb, int v, String label) {
        if (v == 0) return;
        if (sb.length() > 0) sb.append(", ");
        sb.append(v > 0 ? "+" : "").append(v).append(' ').append(label);
    }
}
