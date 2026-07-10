package com.roguelike.util;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Central random-number source for the whole game. Backed by
 * {@link ThreadLocalRandom} so it is contention-free and safe to use from many
 * threads at once (e.g. parallel headless simulations).
 */
public final class RNG {

    private RNG() {}

    private static ThreadLocalRandom r() {
        return ThreadLocalRandom.current();
    }

    /** Inclusive on both ends: [min, max]. */
    public static int between(int min, int max) {
        if (max <= min) return min;
        return min + r().nextInt(max - min + 1);
    }

    /** Roll {@code count} dice of {@code sides} sides each and sum them. */
    public static int roll(int count, int sides) {
        int total = 0;
        for (int i = 0; i < count; i++) {
            total += 1 + r().nextInt(Math.max(1, sides));
        }
        return total;
    }

    public static boolean chance(double probability) {
        return r().nextDouble() < probability;
    }

    public static boolean oneIn(int n) {
        return r().nextInt(Math.max(1, n)) == 0;
    }

    public static <T> T pick(List<T> list) {
        return list.get(r().nextInt(list.size()));
    }
}
