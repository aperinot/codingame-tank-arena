package com.codingame.game;

/** Axis-aligned obstacle: (x,y) is the top-left corner. */
public class Rect {
    public final int x, y, w, h;
    public final int group;

    public Rect(int x, int y, int w, int h, int group) {
        this.x = x; this.y = y; this.w = w; this.h = h; this.group = group;
    }

    public Rect mirror(int group) {
        return new Rect(Constants.WIDTH - x - w, Constants.HEIGHT - y - h, w, h, group);
    }

    /** Distance from a point to the rectangle (0 inside). */
    public double distTo(double px, double py) {
        double dx = Math.max(Math.max(x - px, 0), px - (x + w));
        double dy = Math.max(Math.max(y - py, 0), py - (y + h));
        return Math.hypot(dx, dy);
    }

    /** Gap between two rectangles (0 if they touch or overlap). */
    public double gap(Rect o) {
        double dx = Math.max(0, Math.max(o.x - (x + w), x - (o.x + o.w)));
        double dy = Math.max(0, Math.max(o.y - (y + h), y - (o.y + o.h)));
        return Math.hypot(dx, dy);
    }

    public boolean overlaps(Rect o) {
        return x < o.x + o.w && o.x < x + w && y < o.y + o.h && o.y < y + h;
    }

    /**
     * Earliest t in [0,1] at which segment (ax,ay)->(bx,by) enters the rectangle, -1 if never
     * (Liang-Barsky clipping).
     */
    public double segmentHit(double ax, double ay, double bx, double by) {
        double dx = bx - ax, dy = by - ay;
        double t0 = 0, t1 = 1;
        double[] p = { -dx, dx, -dy, dy };
        double[] q = { ax - x, x + w - ax, ay - y, y + h - ay };
        for (int i = 0; i < 4; i++) {
            if (p[i] == 0) {
                if (q[i] < 0) return -1;
            } else {
                double r = q[i] / p[i];
                if (p[i] < 0) {
                    if (r > t1) return -1;
                    if (r > t0) t0 = r;
                } else {
                    if (r < t0) return -1;
                    if (r < t1) t1 = r;
                }
            }
        }
        return t0;
    }

    @Override
    public String toString() {
        return x + " " + y + " " + w + " " + h;
    }
}
