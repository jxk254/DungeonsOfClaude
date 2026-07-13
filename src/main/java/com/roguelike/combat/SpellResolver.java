package com.roguelike.combat;

import com.roguelike.entity.Monster;
import com.roguelike.entity.Player;
import com.roguelike.magic.Spell;

/**
 * Single source of truth for a spell's effect on one target — the magical
 * counterpart to {@link Combat#attack}. Both the game and the headless balance
 * simulation call this, so the damage / drain-heal / status math cannot drift
 * between them (previously each had its own copy).
 *
 * <p>What stays with the caller, because it legitimately differs between
 * map-based play and the abstract sim: <em>targeting</em> (which monsters are in
 * the blast), mana cost, message logging, and death/XP bookkeeping.
 */
public final class SpellResolver {

    private SpellResolver() {}

    /** Bonus added to a spell's dice: the caster's INT modifier, never negative. */
    public static int spellPower(Player caster) {
        return Math.max(0, Player.statMod(caster.effIntelligence()));
    }

    /**
     * Apply {@code spell}'s per-target effect to {@code target}: roll and deal
     * damage (DAMAGE / DRAIN / POISON), heal the caster for half on DRAIN, and
     * apply POISON / CONFUSE status. Returns the damage dealt (0 for CONFUSE and
     * for the self-cast kinds HEAL / BUFF / DEFENSE, which the caller resolves).
     */
    public static int applyToTarget(Player caster, Spell spell, Monster target) {
        int bonus = spellPower(caster);
        switch (spell.kind) {
            case DAMAGE -> {
                int dmg = spell.roll() + bonus;
                target.damage(dmg);
                return dmg;
            }
            case DRAIN -> {
                int dmg = spell.roll() + bonus;
                target.damage(dmg);
                caster.heal(dmg / 2);
                return dmg;
            }
            case POISON -> {
                int dmg = spell.roll() + bonus;
                target.damage(dmg);
                target.applyPoison(spell.statusTurns);
                return dmg;
            }
            case CONFUSE -> {
                target.applyConfusion(spell.statusTurns);
                return 0;
            }
            default -> {
                return 0;
            }
        }
    }
}
