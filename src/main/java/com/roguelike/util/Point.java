package com.roguelike.util;

/** Simple immutable integer grid coordinate. */
public record Point(int x, int y) {

    public Point translate(int dx, int dy) {
        return new Point(x + dx, y + dy);
    }

    public int distanceTo(Point other) {
        // Chebyshev distance (8-directional movement).
        return Math.max(Math.abs(x - other.x), Math.abs(y - other.y));
    }
}
