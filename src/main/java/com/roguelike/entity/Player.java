package com.roguelike.entity;

import com.roguelike.item.Equipment;
import com.roguelike.item.Inventory;
import com.roguelike.item.ItemRegistry;
import com.roguelike.item.Weapon;
import com.roguelike.magic.Spell;
import com.roguelike.magic.SpellBook;
import com.roguelike.util.RNG;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/** The hero. Built from a {@link Race} + {@link CharClass}. */
public class Player extends Entity {

    private final Race race;
    private final CharClass charClass;
    private final Stats stats;

    private int level = 1;
    private int xp = 0;
    private int gold = 0;

    private int mp;
    private int maxMp;

    // Temporary melee-damage buff (e.g. Divine Aura): +amount for turns remaining.
    private int weaponBuffAmount;
    private int weaponBuffTurns;

    // Protective ward (e.g. Shield): fully invulnerable while turns remain.
    private int invulnerableTurns;

    private final Equipment equipment = new Equipment();
    private final Inventory inventory = new Inventory();
    private final List<Spell> spells = new ArrayList<>();

    public Player(String name, Race race, CharClass charClass) {
        super(name, '@', new Color(0xFFFFFF), 1);
        this.race = race;
        this.charClass = charClass;

        int base = 10;
        this.stats = new Stats(
                base + race.strMod + charClass.strBonus,
                base + race.dexMod + charClass.dexBonus,
                base + race.intMod + charClass.intBonus,
                base + race.conMod + charClass.conBonus);

        // Derived pools.
        this.maxHp = charClass.hpBase + statMod(stats.constitution) + 4;
        this.hp = maxHp;
        // Dedicated casters scale their pool with INT; everyone else gets the small
        // flat pool their class defines, enough to dabble in a learned spell or two.
        this.maxMp = charClass.isSpellcaster()
                ? charClass.mpBase + statMod(stats.intelligence)
                : charClass.mpBase;
        this.mp = maxMp;

        // Starting gear.
        equipment.equip(ItemRegistry.weapon(charClass.startingWeapon));
        equipment.equip(ItemRegistry.armor(charClass.startingArmor));
        for (String spellId : charClass.startingSpells) {
            spells.add(SpellBook.get(spellId));
        }

        // A couple of starting supplies.
        inventory.add(ItemRegistry.get("potion_heal"));
        inventory.add(ItemRegistry.get("potion_heal"));
        if (charClass.isSpellcaster()) {
            inventory.add(ItemRegistry.get("potion_mana"));
        }
        gold = RNG.between(10, 30);
    }

    public static int statMod(int stat) {
        return Math.floorDiv(stat - 10, 2);
    }

    public Race getRace() { return race; }
    public CharClass getCharClass() { return charClass; }

    /** Effective movement-time cost per step: class base scaled by racial agility. */
    public double moveSpeed() { return charClass.moveSpeed * race.moveSpeed; }
    /** Time cost to cast a spell (class spell speed). */
    public double spellSpeed() { return charClass.spellSpeed; }

    /** Apply/refresh a melee-damage buff (e.g. Divine Aura). */
    public void applyWeaponBuff(int amount, int turns) { weaponBuffAmount = amount; weaponBuffTurns = turns; }
    /** Bonus damage added to the player's melee strikes while a buff is active (0 if none). */
    public int weaponDamageBonus() { return weaponBuffTurns > 0 ? weaponBuffAmount : 0; }
    public int getWeaponBuffTurns() { return weaponBuffTurns; }

    /** Raise a protective ward: fully invulnerable for {@code turns} turns. */
    public void applyInvulnerability(int turns) { invulnerableTurns = Math.max(invulnerableTurns, turns); }
    public boolean isInvulnerable() { return invulnerableTurns > 0; }

    /** Also ages the melee buff and invulnerability each turn, atop poison/confusion. */
    @Override
    public int tickStatuses() {
        if (weaponBuffTurns > 0) weaponBuffTurns--;
        if (invulnerableTurns > 0) invulnerableTurns--;
        return super.tickStatuses();
    }
    public Stats getStats() { return stats; }
    public int getLevel() { return level; }
    public int getXp() { return xp; }
    public int getGold() { return gold; }
    public void addGold(int amount) { gold += amount; }
    public int getMp() { return mp; }
    public int getMaxMp() { return maxMp; }
    public Equipment getEquipment() { return equipment; }
    public Inventory getInventory() { return inventory; }
    public List<Spell> getSpells() { return spells; }

    public boolean knowsSpell(Spell spell) { return spells.contains(spell); }

    /** Learn a spell if not already known. Returns false if it was already known. */
    public boolean learnSpell(Spell spell) {
        if (spells.contains(spell)) return false;
        spells.add(spell);
        return true;
    }

    public int xpToNext() {
        return 20 * level;
    }

    public void restoreMana(int amount) {
        mp = Math.min(maxMp, mp + amount);
    }

    public boolean spendMana(int amount) {
        if (mp < amount) return false;
        mp -= amount;
        return true;
    }

    public void buffStrength(int amount) { stats.strength += amount; }
    public void buffDexterity(int amount) { stats.dexterity += amount; }
    public void buffIntelligence(int amount) { stats.intelligence += amount; }

    public void boostMaxHp(int amount) { maxHp += amount; hp += amount; }
    public void boostMaxMp(int amount) { maxMp += amount; mp += amount; }

    // Constitution granted by trinkets adds to the max HP pool. Recomputed
    // whenever equipment changes so the bonus is applied and removed cleanly.
    private int trinketHpBonus = 0;

    public void refreshEquipmentBonuses() {
        int target = equipment.trinketCon() * 3; // +3 max HP per point of CON from trinkets
        int delta = target - trinketHpBonus;
        trinketHpBonus = target;
        maxHp += delta;
        hp += delta;
        if (hp > maxHp) hp = maxHp;
        if (hp < 1) hp = 1;
    }

    // Effective attributes = base stats + bonuses from equipped trinkets.
    public int effStrength() { return stats.strength + equipment.trinketStr(); }
    public int effDexterity() { return stats.dexterity + equipment.trinketDex(); }
    public int effIntelligence() { return stats.intelligence + equipment.trinketInt(); }
    public int effConstitution() { return stats.constitution + equipment.trinketCon(); }

    public boolean usesRangedWeapon() {
        Weapon w = equipment.getWeapon();
        return w != null && w.isRanged();
    }

    /** The stat modifier that governs the equipped weapon. */
    private int weaponMod() {
        return usesRangedWeapon() ? statMod(effDexterity()) : statMod(effStrength());
    }

    @Override
    public int attackPower() {
        return weaponMod() + (level - 1) + 2 + equipment.trinketAttack();
    }

    @Override
    public int defensePower() {
        int dexBonus = Math.max(0, statMod(effDexterity()));
        return equipment.totalDefense() + dexBonus;
    }

    @Override
    public int rollDamage() {
        Weapon w = equipment.getWeapon();
        int base = (w != null) ? w.rollDamage() : RNG.roll(1, 2);
        return Math.max(1, base + weaponMod());
    }

    /** Returns true if a level-up occurred (possibly several). */
    public boolean gainXp(int amount) {
        xp += amount;
        boolean leveled = false;
        while (xp >= xpToNext()) {
            xp -= xpToNext();
            levelUp();
            leveled = true;
        }
        return leveled;
    }

    private void levelUp() {
        level++;
        int hpGain = charClass.hpPerLevel + Math.max(0, statMod(stats.constitution));
        maxHp += hpGain;
        hp += hpGain; // heal by the amount gained
        if (charClass.isSpellcaster()) {
            int mpGain = charClass.mpPerLevel + Math.max(0, statMod(stats.intelligence));
            maxMp += mpGain;
            mp += mpGain;
        } else if (charClass.mpPerLevel > 0) {
            // Non-casters gain only their small flat step (no INT scaling).
            maxMp += charClass.mpPerLevel;
            mp += charClass.mpPerLevel;
        }
        // Every other level, a small attribute bump in the class's key stat.
        if (level % 2 == 0) {
            switch (charClass.levelUpStat) {
                case INT -> stats.intelligence++;
                case DEX -> stats.dexterity++;
                case CON -> stats.constitution++;
                case STR -> stats.strength++;
            }
        }
    }

    /** Full-heal used when descending stairs feels too generous; used sparingly. */
    public void fullHeal() {
        hp = maxHp;
        mp = maxMp;
    }

    public void restBetweenLevels() {
        heal(maxHp / 4);
        restoreMana(maxMp / 4);
    }
}
