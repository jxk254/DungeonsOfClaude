package com.roguelike.combat;

import com.roguelike.entity.Entity;
import com.roguelike.entity.Monster;
import com.roguelike.entity.Player;
import com.roguelike.item.DamageType;
import com.roguelike.item.Weapon;
import com.roguelike.game.MessageLog;
import com.roguelike.util.RNG;

/** Resolves melee/ranged attacks and applies on-hit status effects. */
public final class Combat {

    private Combat() {}

    /**
     * Perform one attack from {@code attacker} against {@code defender}.
     *
     * <p>{@code log} may be {@code null} (e.g. the headless balance simulation),
     * in which case no messages are produced and none of the message strings are
     * built — the resolution itself is identical, so callers share one code path.
     */
    public static void attack(Entity attacker, Entity defender, MessageLog log) {
        // A protective ward (e.g. Shield) makes the target briefly invulnerable.
        if (defender instanceof Player warded && warded.isInvulnerable()) {
            if (log != null) log.add("Your ward turns aside " + object(attacker) + "'s attack.",
                    MessageLog.SYSTEM);
            return;
        }

        int die = RNG.roll(1, 20);
        int roll = die + attacker.attackPower();
        int target = 10 + defender.defensePower();

        boolean attackerIsPlayer = attacker instanceof Player;

        if (roll < target) {
            if (log != null) log.add(subject(attacker) + " miss" + (attackerIsPlayer ? "" : "es")
                    + " " + object(defender) + ".", MessageLog.DEFAULT);
            return;
        }

        boolean crit = die == 20; // a natural 20 always crits
        int damage = attacker.rollDamage();
        if (crit) damage *= 2;
        // A melee empowerment (e.g. Divine Aura) adds holy might to the player's
        // melee strikes only — ranged attacks don't benefit.
        if (attacker instanceof Player pl) {
            Weapon w = pl.getEquipment().getWeapon();
            if (w != null && !w.isRanged()) damage += pl.weaponDamageBonus();
        }
        defender.damage(damage);

        if (log != null) {
            String verb = crit ? "critically hit" : "hit";
            java.awt.Color color = attackerIsPlayer ? MessageLog.GOOD : MessageLog.BAD;
            log.add(subject(attacker) + " " + verb + (attackerIsPlayer ? "" : "s") + " "
                    + object(defender) + " for " + damage + " damage.", color);
        }

        // On-hit effects only matter against a still-living target; the death
        // itself is announced by the caller (die() for the player, onMonsterKilled
        // for monsters) so it is not duplicated here.
        if (defender.isAlive()) {
            applyOnHit(attacker, defender, log);
        }
    }

    private static void applyOnHit(Entity attacker, Entity defender, MessageLog log) {
        if (attacker instanceof Monster m) {
            switch (m.getTrait()) {
                case POISON -> {
                    defender.applyPoison(4);
                    if (log != null) log.add(capitalize(object(defender)) + " is poisoned!", MessageLog.WARN);
                }
                case CONFUSE -> {
                    if (RNG.chance(0.4)) {
                        defender.applyConfusion(3);
                        if (log != null) log.add(capitalize(object(defender)) + " is confused!", MessageLog.MAGIC);
                    }
                }
                case FIRE -> {
                    int burn = RNG.roll(1, 3);
                    defender.damage(burn);
                    if (log != null) log.add(capitalize(object(defender)) + " is scorched for " + burn + " more!",
                            MessageLog.WARN);
                }
                default -> { }
            }
        } else if (attacker instanceof Player p) {
            Weapon w = p.getEquipment().getWeapon();
            if (w != null && w.getDamageType() == DamageType.POISON) {
                defender.applyPoison(4);
                if (log != null) log.add(capitalize(object(defender)) + " is envenomed!", MessageLog.WARN);
            }
        }
    }

    private static String subject(Entity e) {
        return (e instanceof Player) ? "You" : "The " + e.getName();
    }

    private static String object(Entity e) {
        return (e instanceof Player) ? "you" : "the " + e.getName();
    }

    private static String capitalize(String s) {
        if (s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
