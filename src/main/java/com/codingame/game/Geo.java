package com.codingame.game;

public final class Geo {
    private Geo() {}

    /** Normalizes an angle in degrees to [0, 360). */
    public static int norm360(int a) {
        int r = a % 360;
        return r < 0 ? r + 360 : r;
    }

    /** Normalizes an angle in degrees to (-180, 180]. */
    public static double norm180(double a) {
        double r = a % 360.0;
        if (r <= -180) r += 360;
        if (r > 180) r -= 360;
        return r;
    }

    /** Angle in degrees from (x1,y1) towards (x2,y2). 0 = east, 90 = south (y axis points down). */
    public static double angleTo(double x1, double y1, double x2, double y2) {
        return Math.toDegrees(Math.atan2(y2 - y1, x2 - x1));
    }

    public static double dist(double x1, double y1, double x2, double y2) {
        return Math.hypot(x2 - x1, y2 - y1);
    }

    public static double cosDeg(double a) {
        return Math.cos(Math.toRadians(a));
    }

    public static double sinDeg(double a) {
        return Math.sin(Math.toRadians(a));
    }

    /**
     * Rotates current angle towards target by at most maxTurn degrees.
     * Returns the new angle in [0,360).
     */
    public static int rotateTowards(int current, double target, int maxTurn) {
        int diff = (int) Math.round(norm180(target - current));
        if (diff > maxTurn) diff = maxTurn;
        if (diff < -maxTurn) diff = -maxTurn;
        return norm360(current + diff);
    }

    /**
     * Earliest t in [0,1] at which the segment (ax,ay)->(bx,by) comes within radius of (cx,cy),
     * or -1 if it never does.
     */
    public static double segmentCircleHit(double ax, double ay, double bx, double by, double cx, double cy, double radius) {
        double dx = bx - ax, dy = by - ay;
        double fx = ax - cx, fy = ay - cy;
        double a = dx * dx + dy * dy;
        double c = fx * fx + fy * fy - radius * radius;
        if (c <= 0) return 0;
        if (a == 0) return -1;
        double b = 2 * (fx * dx + fy * dy);
        double disc = b * b - 4 * a * c;
        if (disc < 0) return -1;
        double t = (-b - Math.sqrt(disc)) / (2 * a);
        if (t < 0 || t > 1) return -1;
        return t;
    }
}
