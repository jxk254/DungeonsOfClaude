package com.roguelike.entity;

import com.roguelike.item.DamageType;
import com.roguelike.util.RNG;

/** A live monster instance created from a {@link MonsterType} template. */
public class Monster extends Entity {

    private final MonsterType type;

    public Monster(MonsterType type) {
        super(type.name, type.glyph, type.color, type.maxHp);
        this.type = type;
    }

    public MonsterType getType() { return type; }
    public int getXpReward() { return type.xp; }
    public MonsterType.Trait getTrait() { return type.trait; }
    public boolean isBoss() { return type.boss; }
    public DamageType getDamageType() { return type.damageType; }

    public boolean isRanged() {
        return type.trait == MonsterType.Trait.RANGED;
    }

    @Override
    public int attackPower() {
        return type.attack;
    }

    @Override
    public int defensePower() {
        return type.defense;
    }

    @Override
    public int rollDamage() {
        return RNG.roll(type.diceCount, type.diceSides) + type.damageBonus;
    }

    @Override
    public int tickStatuses() {
        int poison = super.tickStatuses();
        if (type.trait == MonsterType.Trait.REGEN && isAlive() && hp < maxHp) {
            heal(1);
        }
        return poison;
    }
}
