package com.roguelike.util;

/**
 * Recursive shadow-casting field of view.
 * The caller supplies opacity queries and receives visibility callbacks.
 */
public final class FOV {

    public interface OpacityMap {
        boolean isOpaque(int x, int y);
        boolean inBounds(int x, int y);
    }

    public interface VisitFunction {
        void visit(int x, int y);
    }

    // Multipliers for transforming coordinates into the eight octants.
    private static final int[][] MULT = {
            {1, 0, 0, -1, -1, 0, 0, 1},
            {0, 1, -1, 0, 0, -1, 1, 0},
            {0, 1, 1, 0, 0, -1, -1, 0},
            {1, 0, 0, 1, -1, 0, 0, -1}
    };

    private FOV() {}

    public static void compute(OpacityMap map, int ox, int oy, int radius, VisitFunction visit) {
        visit.visit(ox, oy);
        for (int octant = 0; octant < 8; octant++) {
            castLight(map, visit, ox, oy, radius, 1, 1.0f, 0.0f,
                    MULT[0][octant], MULT[1][octant], MULT[2][octant], MULT[3][octant]);
        }
    }

    private static void castLight(OpacityMap map, VisitFunction visit,
                                  int cx, int cy, int radius, int row,
                                  float startSlope, float endSlope,
                                  int xx, int xy, int yx, int yy) {
        if (startSlope < endSlope) return;
        float nextStart = startSlope;
        for (int i = row; i <= radius; i++) {
            boolean blocked = false;
            int dy = -i;
            for (int dx = -i; dx <= 0; dx++) {
                float leftSlope = (dx - 0.5f) / (dy + 0.5f);
                float rightSlope = (dx + 0.5f) / (dy - 0.5f);
                if (startSlope < rightSlope) continue;
                if (endSlope > leftSlope) break;

                int ax = cx + dx * xx + dy * xy;
                int ay = cy + dx * yx + dy * yy;
                if (!map.inBounds(ax, ay)) continue;

                if (dx * dx + dy * dy <= radius * radius) {
                    visit.visit(ax, ay);
                }

                if (blocked) {
                    if (map.isOpaque(ax, ay)) {
                        nextStart = rightSlope;
                    } else {
                        blocked = false;
                        startSlope = nextStart;
                    }
                } else if (map.isOpaque(ax, ay) && i < radius) {
                    blocked = true;
                    castLight(map, visit, cx, cy, radius, i + 1, startSlope, leftSlope, xx, xy, yx, yy);
                    nextStart = rightSlope;
                }
            }
            if (blocked) break;
        }
    }
}
