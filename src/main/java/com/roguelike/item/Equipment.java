package com.roguelike.item;

/**
 * Everything the hero has equipped: a weapon, body armour, a shield, four
 * apparel slots (helmet, gloves, boots, cloak), an amulet and two rings.
 */
public class Equipment {
    private Weapon weapon;
    private Armor body;
    private Armor shield;
    private Armor helmet;
    private Armor gloves;
    private Armor boots;
    private Armor cloak;
    private Trinket amulet;
    private Trinket ring1;
    private Trinket ring2;

    public Weapon getWeapon() { return weapon; }
    public Armor getBody() { return body; }
    public Armor getShield() { return shield; }
    public Armor getHelmet() { return helmet; }
    public Armor getGloves() { return gloves; }
    public Armor getBoots() { return boots; }
    public Armor getCloak() { return cloak; }
    public Trinket getAmulet() { return amulet; }
    public Trinket getRing1() { return ring1; }
    public Trinket getRing2() { return ring2; }

    /** Equip an item; returns whatever was displaced (may be null). */
    public Item equip(Item item) {
        if (item instanceof Weapon w) {
            Weapon old = weapon;
            weapon = w;
            return old;
        }
        if (item instanceof Armor a) {
            switch (a.getSlot()) {
                case SHIELD -> { Armor old = shield; shield = a; return old; }
                case HELMET -> { Armor old = helmet; helmet = a; return old; }
                case GLOVES -> { Armor old = gloves; gloves = a; return old; }
                case BOOTS -> { Armor old = boots; boots = a; return old; }
                case CLOAK -> { Armor old = cloak; cloak = a; return old; }
                default -> { Armor old = body; body = a; return old; }
            }
        }
        if (item instanceof Trinket t) {
            if (t.getSlot() == Trinket.Slot.AMULET) {
                Trinket old = amulet; amulet = t; return old;
            }
            // Rings: fill an empty finger, else replace the first ring.
            if (ring1 == null) { ring1 = t; return null; }
            if (ring2 == null) { ring2 = t; return null; }
            Trinket old = ring1; ring1 = t; return old;
        }
        return null;
    }

    public Armor unequipShield() {
        Armor old = shield;
        shield = null;
        return old;
    }

    /** Remove a specific equipped item from whatever slot holds it. */
    public boolean unequip(Item item) {
        if (item == null) return false;
        if (item == weapon) { weapon = null; return true; }
        if (item == body)   { body = null;   return true; }
        if (item == shield) { shield = null; return true; }
        if (item == helmet) { helmet = null; return true; }
        if (item == gloves) { gloves = null; return true; }
        if (item == boots)  { boots = null;  return true; }
        if (item == cloak)  { cloak = null;  return true; }
        if (item == amulet) { amulet = null; return true; }
        if (item == ring1)  { ring1 = null;  return true; }
        if (item == ring2)  { ring2 = null;  return true; }
        return false;
    }

    /** Total defence from all armour slots, shields and trinkets. */
    public int totalDefense() {
        int d = 0;
        if (body != null) d += body.getDefense();
        if (helmet != null) d += helmet.getDefense();
        if (gloves != null) d += gloves.getDefense();
        if (boots != null) d += boots.getDefense();
        if (cloak != null) d += cloak.getDefense();
        if (shield != null && !(weapon != null && weapon.isTwoHanded())) d += shield.getDefense();
        d += trinketDefense();
        return d;
    }

    // ---- trinket bonus aggregation -------------------------------------
    public int trinketStr() { return sum(Trinket::getStrBonus); }
    public int trinketDex() { return sum(Trinket::getDexBonus); }
    public int trinketInt() { return sum(Trinket::getIntBonus); }
    public int trinketCon() { return sum(Trinket::getConBonus); }
    public int trinketAttack() { return sum(Trinket::getAttackBonus); }
    public int trinketDefense() { return sum(Trinket::getDefenseBonus); }

    private interface Bonus { int of(Trinket t); }

    private int sum(Bonus b) {
        int total = 0;
        if (amulet != null) total += b.of(amulet);
        if (ring1 != null) total += b.of(ring1);
        if (ring2 != null) total += b.of(ring2);
        return total;
    }
}
